package com.tagtraum.perf.gcviewer.exp.impl;

import com.tagtraum.perf.gcviewer.exp.DataWriter;
import com.tagtraum.perf.gcviewer.exp.DataWriterType;
import com.tagtraum.perf.gcviewer.util.LocalisationHelper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Map;

/**
 * Factory for all available {@link DataWriter} implementations.
 *
 * <p>Date: Feb 1, 2002
 * <p>Time: 10:34:39 AM
 *
 * @author <a href="mailto:hs@tagtraum.com">Hendrik Schreiber</a>
 */
public class DataWriterFactory {
    public static final String GC_PREFERENCES = "gcPreferences";

    /**
     * Standard factory method to retrieve one of the <code>DataWriter</code> implementations.
     * If a DataWriter implementation needs additional configuration, use the other method.
     *
     * @param file file, where to write output to
     * @param type type of DataWriter
     * @return instance of DataWriter according to <code>type</code> parameter
     * @throws IOException unknown DataWriter or problem creating file
     * @see DataWriterFactory#getDataWriter(File, DataWriterType, Map)
     */
    public static DataWriter getDataWriter(File file, DataWriterType type) throws IOException {
        return getDataWriter(file, type, null);
    }

    /**
     * Factory method to retrieve one of the <code>DataWriter</code> implementations including
     * the option to add a map of configuration objects. The map will be passed to the DataWriter,
     * which can use its contents.
     *
     * @param file          file, where to write output to
     * @param type          type of DataWriter
     * @param configuration Map containing additional configuration objects that will be passed
     *                      to the DataWriter. All DataWriters supporting this parameter, need to document, what
     *                      they expect here.
     * @return instance of DataWriter accorting to <code>type</code> parameter
     * @throws IOException unknown DataWriter or problem creating file
     */
    public static DataWriter getDataWriter(File file, DataWriterType type, Map<String, Object> configuration) throws IOException {
        return switch (type) {
            case PLAIN -> new PlainDataWriter(new FileOutputStream(file));
            case CSV -> new CSVDataWriter(new FileOutputStream(file));
            case CSV_TS -> new CSVTSDataWriter(new FileOutputStream(file));
            case SIMPLE -> new SimpleGcWriter(new FileOutputStream(file));
            case SUMMARY -> new SummaryDataWriter(new FileOutputStream(file), configuration);
            case PNG -> new PNGDataWriter(new FileOutputStream(file), configuration);
            case null, default -> throw new IOException(
                    LocalisationHelper.getString("datawriterfactory_instantiation_failed") + " " + file);
        };
    }

}
