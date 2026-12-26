package com.tagtraum.perf.gcviewer.imp;

import com.tagtraum.perf.gcviewer.model.GCResource;
import com.tagtraum.perf.gcviewer.util.LocalisationHelper;

import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.StringTokenizer;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.GZIPInputStream;

/**
 * Detects the GC log format from a sample of the input stream and instantiates the matching
 * {@link DataReader}.
 *
 * @author <a href="mailto:hs@tagtraum.com">Hendrik Schreiber</a>
 */
public class DataReaderFactory {

    private static final int ONE_KB = 1024;
    static final int FOUR_KB = ONE_KB * 4;
    private static final int MAX_ATTEMPT_COUNT = 100;

    @FunctionalInterface
    private interface ReaderCreator {
        DataReader create(GCResource gcResource, InputStream in) throws IOException;
    }

    private record FormatRule(String name, Predicate<String> matches, ReaderCreator creator) {
    }

    /**
     * Ordered format detection rules. More specific formats must appear before more general
     * ones, because the first matching rule wins. Append a rule here when adding support for
     * a new GC log format.
     */
    private static final List<FormatRule> FORMAT_RULES = List.of(
            new FormatRule("IBM 1.4.2", s -> s.contains("since last AF or CON>"),
                    DataReaderIBM1_4_2::new),
            new FormatRule("IBM 1.3.1", s -> s.contains("GC cycle started"),
                    DataReaderIBM1_3_1::new),
            new FormatRule("IBM <1.3.0", s -> s.contains("<AF"),
                    DataReaderIBM1_3_0::new),
            // ...][info][gc        ] or ...][info][safepoint ] (unified JVM logging, JDK 9+)
            new FormatRule("Oracle / OpenJDK unified jvm logging",
                    s -> s.contains("][gc") || s.contains("][safepoint"),
                    DataReaderUnifiedJvmLogging::new),
            new FormatRule("Sun / Oracle / OpenJdk 1.6.x .. 1.8.x G1 collector",
                    s -> s.contains(" (young)") || s.contains("G1Ergonomics")
                            || s.contains(" (mixed)") || s.contains("-XX:+UseG1GC"),
                    (res, in) -> new DataReaderSun1_6_0G1(res, in, GcLogType.SUN1_6G1)),
            new FormatRule("Oracle / OpenJdk 1.8.x", s -> s.contains("CommandLine flags:"),
                    (res, in) -> new DataReaderSun1_6_0(res, in, GcLogType.SUN1_6)),
            // all 1.6 lines end with a block like "[Times: user=1.13 sys=0.08, real=0.95 secs]"
            // "[Pause Init Mark" is Shenandoah with -XX:-PrintGCDetails
            new FormatRule("Sun 1.6.x .. 1.8.x",
                    s -> s.contains("[Times:") || s.contains("[Pause Init Mark"),
                    (res, in) -> new DataReaderSun1_6_0(res, in, GcLogType.SUN1_6)),
            new FormatRule("Sun 1.5.x", s -> s.contains("CMS-initial-mark") || s.contains("PSYoungGen"),
                    (res, in) -> new DataReaderSun1_6_0(res, in, GcLogType.SUN1_5)),
            new FormatRule("Sun 1.4.x", s -> s.contains(": [GC"),
                    (res, in) -> new DataReaderSun1_6_0(res, in, GcLogType.SUN1_4)),
            new FormatRule("Sun 1.3.1",
                    s -> s.contains("[GC") || s.contains("[Full GC") || s.contains("[Inc GC"),
                    (res, in) -> new DataReaderSun1_3_1(res, in, GcLogType.SUN1_3_1)),
            new FormatRule("Sun 1.2.2", s -> s.contains("<GC: managing allocation failure: need "),
                    DataReaderSun1_2_2::new),
            new FormatRule("HP-UX 1.2/1.3/1.4.0",
                    s -> s.indexOf("<GC: ") == 0 && s.contains(">")
                            && new StringTokenizer(s.substring(0, s.indexOf(">") + 1), " ").countTokens() == 20,
                    DataReaderHPUX1_2::new),
            new FormatRule("HP-UX 1.4.1/1.4.2",
                    s -> s.startsWith("<GC: ") && s.contains(">")
                            && new StringTokenizer(s.substring(0, s.indexOf(">") + 1), " ").countTokens() == 22,
                    DataReaderHPUX1_4_1::new),
            new FormatRule("IBM J9 R26 / R27 / R28",
                    s -> s.contains("<verbosegc")
                            && (s.contains("version=\"R26_Java6") || s.contains("version=\"R27_Java7")
                            || s.contains("version=\"R28_Java8")),
                    DataReaderIBM_J9_R28::new),
            new FormatRule("IBM J9 5.0", s -> s.contains("<verbosegc version=\""),
                    DataReaderIBM_J9_5_0::new),
            new FormatRule("IBM i5/OS 1.4.2", s -> s.contains("starting collection, threshold allocation reached."),
                    DataReaderIBMi5OS1_4_2::new),
            new FormatRule("Go", s -> s.contains("\ngc "), DataReaderGo::new)
    );

    private GCResource gcResource;

    /**
     * Returns the {@link DataReader} determined by content analysis. If no datareader can
     * be determined, an Exception is thrown.
     *
     * @param gcResource resource information for inputStream
     * @param inStream   input stream to be read
     * @return DataReader appropriate datareader if it could be determined
     * @throws IOException if no appropriate datareader could be determined
     */
    public DataReader getDataReader(GCResource gcResource, InputStream inStream) throws IOException {
        this.gcResource = gcResource;
        InputStream in = new BufferedInputStream(inStream, FOUR_KB);
        // isGZipped relies on streams to support "mark" -> BufferedInputStream does
        if (isGZipped(in)) {
            getLogger().info("GZip stream detected");
            in = new BufferedInputStream(new GZIPInputStream(in, FOUR_KB), FOUR_KB);
        }

        DataReader dataReader = null;
        long nextPos = 0;
        String chunkOfLastLine = null;
        int attemptCount = 0;
        String s = "";
        while (attemptCount < MAX_ATTEMPT_COUNT) {
            in.mark(FOUR_KB + (int) nextPos);
            if (nextPos > 0) {
                long skipped = in.skip(nextPos);
                if (skipped != nextPos) {
                    break;
                }
            }
            byte[] buf = new byte[FOUR_KB];
            int length = in.read(buf);
            in.reset();

            if (length <= 0) {
                break;
            }
            nextPos += length;

            s = new String(buf, 0, length, StandardCharsets.US_ASCII);
            // prepend chunk of last block
            if (chunkOfLastLine != null && !chunkOfLastLine.isEmpty()) {
                s = chunkOfLastLine + s;
            }
            // deal with chunk of last line in the new block; cut it from end of block
            chunkOfLastLine = getChunkOfLastLine(s);
            if (!chunkOfLastLine.isEmpty()) {
                s = s.substring(0, s.lastIndexOf(chunkOfLastLine));
            }

            dataReader = getDataReaderBySample(s, gcResource, in);
            if (dataReader != null) {
                break;
            }

            attemptCount++;
        }

        if (dataReader == null) {
            if (getLogger().isLoggable(Level.SEVERE)) {
                getLogger().severe(LocalisationHelper.getString("datareaderfactory_instantiation_failed")
                        + "\ncontent:"
                        + "\n" + s);
            }
            throw new IOException(LocalisationHelper.getString("datareaderfactory_instantiation_failed"));
        }
        return dataReader;
    }

    private String getChunkOfLastLine(String currentTextBlock) {
        int index = currentTextBlock.lastIndexOf('\n');
        return index >= 0 ? currentTextBlock.substring(index + 1) : "";
    }

    private DataReader getDataReaderBySample(String s, GCResource gcResource, InputStream in) throws IOException {
        // JRockit needs a closer look at the sample to distinguish 1.4 / 1.5 / 1.6
        // if there is a "[memory ]" somewhere in the first chunk of the logs, it is JRockit
        if (s.contains("[memory ]")) {
            return detectJRockit(s, gcResource, in);
        }

        for (FormatRule rule : FORMAT_RULES) {
            if (rule.matches().test(s)) {
                if (getLogger().isLoggable(Level.INFO)) {
                    getLogger().info("File format: " + rule.name());
                }
                return rule.creator().create(gcResource, in);
            }
        }
        return null;
    }

    private DataReader detectJRockit(String s, GCResource gcResource, InputStream in) throws IOException {
        int startOfRealLog = s.lastIndexOf("<");
        // skip ahead of <start>-<end>: <type> <before>KB-><after>KB (<heap>KB
        String realLog = startOfRealLog >= 0 ? s.substring(startOfRealLog) : s;
        if (!realLog.contains("->")) {
            return null; // No GC logs of format 1641728K->148365K (3145728K) yet, read next chunk
        }
        // JRockit 1.5 and 1.6 logs look like: [memory ][Tue Nov 13 08:39:01 2012][01684] [OC#1]
        if (realLog.contains("[YC#") || realLog.contains("[OC#")) {
            if (getLogger().isLoggable(Level.INFO)) getLogger().info("File format: JRockit 1.6");
            return new DataReaderJRockit1_6_0(gcResource, in);
        } else if (!realLog.contains("\n[memory") && !realLog.contains("[INFO ][memory")) {
            // Only JRockit 1.4 can have GC logs with verbose timestamp preceding "[memory ]"
            // [Wed Nov 16 15:19:38 2005][29147][memory ] 30.485-30.596: GC 23386K->8321K (32768K), 29.223 ms
            if (getLogger().isLoggable(Level.INFO)) getLogger().info("File format: JRockit 1.4.2");
            return new DataReaderJRockit1_4_2(gcResource, in);
        } else {
            // may include some non-verbose JRockit 1.4 logs but should parse correctly as 1.5
            if (getLogger().isLoggable(Level.INFO)) getLogger().info("File format: JRockit 1.5");
            return new DataReaderJRockit1_5_0(gcResource, in);
        }
    }

    private Logger getLogger() {
        return gcResource.getLogger();
    }

    /**
     * Checks whether the given input stream is in GZIP format.
     *
     * @param in The input stream
     * @return {@code true} if the first two bytes are equal to the GZIP_MAGIC number
     * @throws IOException on read error
     */
    private boolean isGZipped(final InputStream in) throws IOException {
        int firstBytes = 0;
        if (in.markSupported()) {
            in.mark(2);
            final int b1 = in.read();
            final int b2 = in.read();
            if (b2 < 0) {
                throw new EOFException();
            }
            firstBytes = (b2 << 8) | b1;
            in.reset();
        } else {
            getLogger().warning("mark() not supported for current stream!");
        }

        return firstBytes == GZIPInputStream.GZIP_MAGIC;
    }

}
