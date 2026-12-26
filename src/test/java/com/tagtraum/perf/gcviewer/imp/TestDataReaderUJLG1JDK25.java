package com.tagtraum.perf.gcviewer.imp;

import com.tagtraum.perf.gcviewer.UnittestHelper;
import com.tagtraum.perf.gcviewer.UnittestHelper.FOLDER;
import com.tagtraum.perf.gcviewer.model.AbstractGCEvent;
import com.tagtraum.perf.gcviewer.model.GCModel;
import org.junit.Test;

import java.io.IOException;
import java.util.Iterator;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertThat;
import static org.junit.Assert.assertTrue;

/**
 * Tests unified JVM logging for G1 events produced by OpenJDK 25
 * ({@code -Xlog:gc=info:file=gc.log:time,uptime,level,tags}).
 */
public class TestDataReaderUJLG1JDK25 {

    private GCModel getGCModelFromLogFile(String fileName) throws IOException {
        return UnittestHelper.getGCModelFromLogFile(fileName, FOLDER.OPENJDK_UJL, DataReaderUnifiedJvmLogging.class);
    }

    @Test
    public void testG1DefaultsWithEvacuationFailure() throws IOException {
        GCModel model = getGCModelFromLogFile("sample-ujl-jdk25-g1-gc-defaults.txt");

        assertThat("number of events", model.size(), is(29));
        assertTrue("datestamp available", model.hasDateStamp());

        boolean foundEvacuationFailure = false;
        Iterator<AbstractGCEvent<?>> events = model.getEvents();
        while (events.hasNext()) {
            AbstractGCEvent<?> event = events.next();
            if (event.getTypeAsString().contains("Evacuation Failure: Allocation")) {
                foundEvacuationFailure = true;
                assertThat("pause", event.getPause(), closeTo(0.000557, 0.0000001));
                assertThat("heap before", event.getPreUsed(), is(49 * 1024));
                assertThat("heap after", event.getPostUsed(), is(49 * 1024));
                assertThat("total heap", event.getTotal(), is(64 * 1024));
            }
        }
        assertTrue("evacuation failure event parsed", foundEvacuationFailure);
    }
}
