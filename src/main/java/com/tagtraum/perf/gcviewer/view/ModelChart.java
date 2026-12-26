package com.tagtraum.perf.gcviewer.view;

/**
 * Interface with all important methods for the model chart showing the graphs of the gc file.
 *
 * @author <a href="mailto:hs@tagtraum.com">Hendrik Schreiber</a>
 * Date: May 5, 2005
 * Time: 2:43:39 PM
 */
public interface ModelChart {
    double getScaleFactor();

    void setScaleFactor(double scaleFactor);

    boolean isShowGCTimesLine();

    void setShowGCTimesLine(boolean showGCTimesLine);

    boolean isShowGCTimesRectangles();

    void setShowGCTimesRectangles(boolean showGCTimesRectangles);

    boolean isShowFullGCLines();

    void setShowFullGCLines(boolean showFullGCLines);

    boolean isShowIncGCLines();

    void setShowIncGCLines(boolean showIncGCLines);

    boolean isShowTotalMemoryLine();

    void setShowTotalMemoryLine(boolean showTotalMemoryLine);

    boolean isShowUsedMemoryLine();

    void setShowUsedMemoryLine(boolean showUsedMemoryLine);

    boolean isShowUsedYoungMemoryLine();

    void setShowUsedYoungMemoryLine(boolean showUsedYoungMemoryLine);

    boolean isShowUsedTenuredMemoryLine();

    void setShowUsedTenuredMemoryLine(boolean showUsedTenuredMemoryLine);

    boolean isShowTenured();

    void setShowTenured(boolean showTenured);

    boolean isShowYoung();

    void setShowYoung(boolean showYoung);

    boolean isShowInitialMarkLevel();

    void setShowInitialMarkLevel(boolean showInitialMarkLevel);

    boolean isShowConcurrentCollectionBeginEnd();

    void setShowConcurrentCollectionBeginEnd(boolean showConcurrentCollectionBeginEnd);

    void setRunningTime(double runningTime);

    long getFootprint();

    void setFootprint(long footPrint);

    double getMaxPause();

    void setMaxPause(double maxPause);

    boolean isAntiAlias();

    void setAntiAlias(boolean antiAlias);

    void resetPolygonCache();

    boolean isShowDateStamp();

    void setShowDateStamp(boolean showDateStamp);

}
