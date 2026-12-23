package com.example.engine

import com.example.core.model.AspectRatio
import com.example.core.model.ColorGrading
import com.example.core.model.CustomCanvasPreset
import com.example.core.model.FilterType
import com.example.core.model.Keyframe
import com.example.core.model.Project
import com.example.core.model.SpeedCurveType
import com.example.core.model.VideoClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoEngineTest {

  @Test
  fun uniformSpeedClipsAreAllowedInMedia3Export() {
    val base = VideoClip(
      id = "speed-export",
      uri = "content://video",
      title = "Speed export",
      sourceDurationMs = 10000L,
      trimEndMs = 10000L
    )

    assertTrue(ExportEngine.isUniformSpeedExportSupported(base))
    assertTrue(ExportEngine.isUniformSpeedExportSupported(base.copy(speed = 0.5f)))
    assertTrue(ExportEngine.isUniformSpeedExportSupported(base.copy(speed = 2f)))
  }

  @Test
  fun freezeFramesUseStillImageExportAndRejectReverseFreezeFrames() {
    val base = VideoClip(
      id = "freeze-export",
      uri = "content://video",
      title = "Freeze export",
      sourceDurationMs = 10000L,
      trimEndMs = 10000L
    )

    assertTrue(ExportEngine.isClipExportSupported(base.copy(isFreezeFrame = true)))
    assertTrue(!ExportEngine.isUniformSpeedExportSupported(base.copy(isFreezeFrame = true)))
    assertTrue(!ExportEngine.isClipExportSupported(base.copy(isFreezeFrame = true, isReversed = true)))
    assertTrue(!ExportEngine.isClipExportSupported(base.copy(isFreezeFrame = true, speedCurve = SpeedCurveType.HERO_RAMP)))
  }

  @Test
  fun unsupportedSpeedModesRemainBlockedFromExport() {
    val base = VideoClip(
      id = "speed-export-unsupported",
      uri = "content://video",
      title = "Unsupported speed export",
      sourceDurationMs = 10000L,
      trimEndMs = 10000L
    )

    assertTrue(!ExportEngine.isUniformSpeedExportSupported(base.copy(speedCurve = SpeedCurveType.HERO_RAMP)))
    assertTrue(ExportEngine.isUniformSpeedExportSupported(base.copy(isReversed = true)))
    assertTrue(!ExportEngine.isUniformSpeedExportSupported(base.copy(isFreezeFrame = true)))
    assertTrue(!ExportEngine.isUniformSpeedExportSupported(base.copy(speed = 0.1f)))
  }

  @Test
  fun testTimecodeFormatting() {
    val ms = 65500L // 1 minute, 5 seconds, 15 frames at 30fps
    val tc = VideoEngine.formatTimecode(ms, 30)
    assertEquals("01:05:15", tc)
  }

  @Test
  fun testResolveActiveClip() {
    val clips = listOf(
      VideoClip(id = "c1", uri = "uri1", title = "Clip 1", sourceDurationMs = 5000L, trimStartMs = 0L, trimEndMs = 5000L),
      VideoClip(id = "c2", uri = "uri2", title = "Clip 2", sourceDurationMs = 6000L, trimStartMs = 0L, trimEndMs = 6000L)
    )

    val state1 = VideoEngine.resolveActiveClip(clips, 2000L)
    assertNotNull(state1)
    assertEquals("c1", state1!!.clip.id)
    assertEquals(2000L, state1.localTimeMs)

    val state2 = VideoEngine.resolveActiveClip(clips, 7000L)
    assertNotNull(state2)
    assertEquals("c2", state2!!.clip.id)
    assertEquals(2000L, state2.localTimeMs)
  }

  @Test
  fun resolveActiveClipReturnsNullAfterProjectEnd() {
    val clips = listOf(
      VideoClip(id = "c1", uri = "uri1", title = "Clip 1", sourceDurationMs = 5000L, trimEndMs = 5000L),
      VideoClip(id = "c2", uri = "uri2", title = "Clip 2", sourceDurationMs = 6000L, trimEndMs = 6000L)
    )

    assertEquals(null, VideoEngine.resolveActiveClip(clips, 11001L))
    assertEquals("c2", VideoEngine.resolveActiveClip(clips, 11000L)?.clip?.id)
  }

  @Test
  fun testSplitAndMergeClipRoundTrip() {
    val clips = listOf(
      VideoClip(id = "c1", uri = "uri1", title = "Clip 1", sourceDurationMs = 10000L, trimStartMs = 0L, trimEndMs = 10000L)
    )

    val splitClips = VideoEngine.splitClipAtPlayhead(clips, 4000L)
    assertEquals(2, splitClips.size)
    assertEquals(4000L, splitClips[0].trimEndMs)
    assertEquals(4000L, splitClips[1].trimStartMs)

    val merged = VideoEngine.mergeWithNextClip(splitClips, splitClips[0].id)
    assertEquals(1, merged.size)
    assertEquals(0L, merged[0].trimStartMs)
    assertEquals(10000L, merged[0].trimEndMs)
  }

  @Test
  fun testFreezeFrameAndReversePlayback() {
    val clip = VideoClip(
      id = "c1",
      uri = "uri1",
      title = "Action",
      sourceDurationMs = 8000L,
      trimStartMs = 0L,
      trimEndMs = 8000L,
      isReversed = true
    )
    val reverseStart = VideoEngine.resolveActiveClip(listOf(clip), 0L)!!
    assertEquals(7999L, reverseStart.localTimeMs)
    val revState = VideoEngine.resolveActiveClip(listOf(clip), 2000L)!!
    assertEquals(5999L, revState.localTimeMs)
    val reverseEnd = VideoEngine.resolveActiveClip(listOf(clip), clip.effectiveDurationMs)!!
    assertEquals(0L, reverseEnd.localTimeMs)

    val withFreeze = VideoEngine.createFreezeFrame(listOf(clip), 2000L)
    assertEquals(2, withFreeze.size)
    assertTrue(withFreeze[1].isFreezeFrame)
    assertEquals(3000L, withFreeze[1].effectiveDurationMs)
  }

  @Test
  fun pipTrackTimelineRejectsOverlapsAndClipsBeyondMainVideo() {
    val first = VideoClip(
      id = "pip-a",
      uri = "content://pip-a",
      title = "PIP A",
      trackIndex = 1,
      timelineStartMs = 1000L,
      sourceDurationMs = 2000L,
      trimEndMs = 2000L
    )
    val second = VideoClip(
      id = "pip-b",
      uri = "content://pip-b",
      title = "PIP B",
      trackIndex = 1,
      timelineStartMs = 3000L,
      sourceDurationMs = 1000L,
      trimEndMs = 1000L
    )

    assertTrue(ExportEngine.isPipTrackTimelineSupported(listOf(first, second), 5000L))
    assertTrue(!ExportEngine.isPipTrackTimelineSupported(listOf(first, second.copy(timelineStartMs = 2500L)), 5000L))
    assertTrue(!ExportEngine.isPipTrackTimelineSupported(listOf(second.copy(timelineStartMs = 4500L)), 5000L))
  }

  @Test
  fun transitionProgressStartsAtConfiguredWindowAndReachesOneAtCut() {
    val first = VideoClip(
      id = "transition-a",
      uri = "a",
      title = "A",
      sourceDurationMs = 4000L,
      trimEndMs = 4000L,
      transitionType = com.example.core.model.TransitionType.CROSSFADE,
      transitionDurationMs = 1000L
    )
    val second = VideoClip(
      id = "transition-b",
      uri = "b",
      title = "B",
      sourceDurationMs = 3000L,
      trimEndMs = 3000L
    )

    assertEquals(0f, VideoEngine.resolveActiveClip(listOf(first, second), 2500L)!!.transitionProgress, 0.001f)
    assertEquals(0.5f, VideoEngine.resolveActiveClip(listOf(first, second), 3500L)!!.transitionProgress, 0.001f)
    assertEquals(0.999f, VideoEngine.resolveActiveClip(listOf(first, second), 3999L)!!.transitionProgress, 0.002f)
    val afterCut = VideoEngine.resolveActiveClip(listOf(first, second), 4000L)!!
    assertEquals(0f, afterCut.transitionProgress, 0.001f)
    assertEquals("transition-b", afterCut.clip.id)
    assertEquals(1000L, afterCut.localTimeMs)
    assertEquals(3000L, afterCut.clipStartTimelineMs)
  }

  @Test
  fun crossfadeTimelineStartsNextClipBeforeOutgoingClipEnds() {
    val first = VideoClip(
      id = "fade-out",
      uri = "a",
      title = "A",
      sourceDurationMs = 4000L,
      trimEndMs = 4000L,
      transitionType = com.example.core.model.TransitionType.CROSSFADE,
      transitionDurationMs = 800L
    )
    val second = VideoClip(
      id = "fade-in",
      uri = "b",
      title = "B",
      sourceDurationMs = 3000L,
      trimEndMs = 3000L
    )
    val duringTransition = VideoEngine.resolveActiveClip(listOf(first, second), 3500L)!!
    assertEquals("fade-out", duringTransition.clip.id)
    assertEquals(0.375f, duringTransition.transitionProgress, 0.001f)
    val afterCut = VideoEngine.resolveActiveClip(listOf(first, second), 4000L)!!
    assertEquals("fade-in", afterCut.clip.id)
    assertEquals(800L, afterCut.localTimeMs)
    assertEquals(6200L, Project(name = "transition duration", videoClips = listOf(first, second)).totalDurationMs)
  }

  @Test
  fun reversePlaybackRespectsTrimRangeAndMovesBackwardAcrossTimeline() {
    val clip = VideoClip(
      id = "reverse-trim",
      uri = "uri",
      title = "Reverse trim",
      sourceDurationMs = 9000L,
      trimStartMs = 2000L,
      trimEndMs = 7000L,
      speed = 1f,
      isReversed = true
    )

    val start = VideoEngine.resolveActiveClip(listOf(clip), 0L)!!
    val middle = VideoEngine.resolveActiveClip(listOf(clip), 2500L)!!
    val end = VideoEngine.resolveActiveClip(listOf(clip), clip.effectiveDurationMs)!!

    assertEquals(6999L, start.localTimeMs)
    assertEquals(4499L, middle.localTimeMs)
    assertEquals(2000L, end.localTimeMs)
  }

  @Test
  fun freezeFrameKeepsTheSelectedSourceTimestampForTheWholeClip() {
    val clip = VideoClip(
      id = "freeze-timestamp",
      uri = "uri",
      title = "Freeze",
      sourceDurationMs = 9000L,
      trimStartMs = 1000L,
      trimEndMs = 8000L,
      isFreezeFrame = true,
      freezeFrameAtMs = 4321L
    )

    listOf(0L, 500L, 1500L, 2999L, 3000L).forEach { position ->
      val state = VideoEngine.resolveActiveClip(listOf(clip), position)
      assertEquals(4321L, state?.localTimeMs)
    }
  }

  @Test
  fun testKeyframeInterpolationAndSpeedCurve() {
    val clip = VideoClip(
      id = "c1",
      uri = "uri1",
      title = "Animated",
      sourceDurationMs = 4000L,
      trimStartMs = 0L,
      trimEndMs = 4000L,
      speedCurve = SpeedCurveType.HERO_RAMP,
      keyframes = listOf(
        Keyframe(localTimeMs = 0L, scale = 1.0f, opacity = 0.0f),
        Keyframe(localTimeMs = 2000L, scale = 2.0f, opacity = 1.0f)
      )
    )

    val mid = VideoEngine.resolveActiveClip(listOf(clip), 1000L)!!
    assertEquals(1.5f, mid.interpolatedScale, 0.05f)
    assertEquals(0.5f, mid.interpolatedOpacity, 0.05f)
  }

  @Test
  fun speedCurveUsesIntegratedSourceTimeAndReachesTrimEnd() {
    val curves = listOf(
      SpeedCurveType.UNIFORM to 2000L,
      SpeedCurveType.HERO_RAMP to 2000L,
      SpeedCurveType.BULLET to 2000L,
      SpeedCurveType.FLASH_IN to 2428L,
      SpeedCurveType.FLASH_OUT to 1533L
    )

    curves.forEach { (curve, expectedMidpointMs) ->
      val clip = VideoClip(
        id = curve.name,
        uri = "uri",
        title = curve.name,
        sourceDurationMs = 4000L,
        trimStartMs = 0L,
        trimEndMs = 4000L,
        speedCurve = curve
      )

      val midpoint = VideoEngine.resolveActiveClip(listOf(clip), 2000L)!!
      assertEquals("$curve midpoint", expectedMidpointMs, midpoint.localTimeMs)
      val end = VideoEngine.resolveActiveClip(listOf(clip), clip.effectiveDurationMs)!!
      assertEquals("$curve reaches source trim end", 4000L, end.localTimeMs)
    }
  }


  @Test
  fun playbackSpeedMatchesTheIntegratedSpeedCurveAtEachSegment() {
    val clip = VideoClip(
      id = "speed-rate",
      uri = "uri",
      title = "Speed rate",
      sourceDurationMs = 4000L,
      trimStartMs = 0L,
      trimEndMs = 4000L
    )

    assertEquals(
      1.55f / 1.22f,
      VideoEngine.playbackSpeedAtTimelinePosition(clip.copy(speedCurve = SpeedCurveType.HERO_RAMP), 400L),
      0.001f
    )
    assertEquals(
      0.45f / 1.22f,
      VideoEngine.playbackSpeedAtTimelinePosition(clip.copy(speedCurve = SpeedCurveType.HERO_RAMP), 2000L),
      0.001f
    )
    assertEquals(
      1.80f / 0.93f,
      VideoEngine.playbackSpeedAtTimelinePosition(clip.copy(speedCurve = SpeedCurveType.BULLET), 400L),
      0.001f
    )
    assertEquals(
      0.35f / 0.93f,
      VideoEngine.playbackSpeedAtTimelinePosition(clip.copy(speedCurve = SpeedCurveType.BULLET), 2000L),
      0.001f
    )
    assertEquals(
      1f,
      VideoEngine.playbackSpeedAtTimelinePosition(clip.copy(speedCurve = SpeedCurveType.FLASH_IN), 2000L),
      0.001f
    )
    assertEquals(
      1f,
      VideoEngine.playbackSpeedAtTimelinePosition(clip.copy(speedCurve = SpeedCurveType.FLASH_OUT), 2000L),
      0.001f
    )
  }

  @Test
  fun bulletCurveSlowsInMiddleAndReturnsSymmetrically() {
    val clip = VideoClip(
      id = "bullet",
      uri = "uri",
      title = "Bullet",
      sourceDurationMs = 4000L,
      trimStartMs = 0L,
      trimEndMs = 4000L,
      speedCurve = SpeedCurveType.BULLET
    )

    val quarter = VideoEngine.resolveActiveClip(listOf(clip), 1000L)!!
    val midpoint = VideoEngine.resolveActiveClip(listOf(clip), 2000L)!!
    val threeQuarter = VideoEngine.resolveActiveClip(listOf(clip), 3000L)!!

    assertEquals(1623L, quarter.localTimeMs)
    assertEquals(2000L, midpoint.localTimeMs)
    assertEquals(2376L, threeQuarter.localTimeMs)
  }

  @Test
  fun testTrimAndMoveClip() {
    val c1 = VideoClip(id = "c1", uri = "uri1", title = "Clip 1", sourceDurationMs = 10000L, trimStartMs = 0L, trimEndMs = 10000L)
    val c2 = VideoClip(id = "c2", uri = "uri2", title = "Clip 2", sourceDurationMs = 10000L, trimStartMs = 0L, trimEndMs = 10000L)

    val trimmed = VideoEngine.trimClip(listOf(c1, c2), "c1", newTrimStartMs = 1500L, newTrimEndMs = 8000L)
    assertEquals(6500L, trimmed[0].effectiveDurationMs)

    val reordered = VideoEngine.moveClip(trimmed, 0, 1)
    assertEquals("c2", reordered[0].id)
    assertEquals("c1", reordered[1].id)
  }

  @Test
  fun testColorMatrixAndMedia3Effects() {
    val grading = ColorGrading(
      exposure = 0.2f,
      brightness = 0.1f,
      contrast = 1.25f,
      saturation = 1.3f,
      vibrance = 0.2f,
      temperature = -0.2f,
      hue = 15f
    )
    val cm = FilterEngine.calculateColorMatrix(FilterType.KODAK_PORTRA, grading)
    assertEquals(20, cm.values.size)
    assertTrue(cm.values[0] > 0f)

    val glEffects = FilterEngine.buildMedia3ColorEffects(FilterType.KODAK_PORTRA, grading)
    assertTrue(glEffects.size >= 3)
  }

  @Test
  fun testCustomCanvasAndExportPresets() {
    val custom = CustomCanvasPreset(name = "Ultra", width = 1080, height = 1350)
    assertEquals("4:5", custom.aspectLabel)

    val presets = ExportSettings.presetsFor(1080, 1920)
    assertEquals(5, presets.size)
    assertEquals(480, presets.first().width)
    assertEquals(2160, presets.last().width)

    val est = ExportEngine.estimateFileSizeMb(10f, 16f, 320)
    assertTrue(est > 15f && est < 25f)
  }

  @Test
  fun reverseClipsAreAcceptedForUniformSpeedExport() {
    val clip = VideoClip(
      id = "reverse-export",
      uri = "content://video",
      title = "Reverse",
      sourceDurationMs = 5000L,
      trimStartMs = 500L,
      trimEndMs = 4500L,
      isReversed = true
    )
    assertTrue(ExportEngine.isClipExportSupported(clip))
    assertFalse(ExportEngine.isClipExportSupported(clip.copy(speedCurve = SpeedCurveType.HERO_RAMP)))
  }

  @Test
  fun crossfadeAndDissolveOverlapAdjacentMainClipsOnTimeline() {
    val first = VideoClip(
      id = "first",
      uri = "first",
      title = "First",
      sourceDurationMs = 4000L,
      trimEndMs = 4000L,
      transitionType = com.example.core.model.TransitionType.CROSSFADE,
      transitionDurationMs = 800L
    )
    val second = VideoClip(
      id = "second",
      uri = "second",
      title = "Second",
      sourceDurationMs = 3000L,
      trimEndMs = 3000L,
      transitionType = com.example.core.model.TransitionType.DISSOLVE,
      transitionDurationMs = 500L
    )
    val third = VideoClip(
      id = "third",
      uri = "third",
      title = "Third",
      sourceDurationMs = 2000L,
      trimEndMs = 2000L
    )
    val starts = ExportEngine.calculateMainClipTimelineStarts(listOf(first, second, third))
    assertEquals(0L, starts["first"])
    assertEquals(3200L, starts["second"])
    assertEquals(5700L, starts["third"])
  }

  @Test
  fun testProjectDurationCalculation() {
    val project = Project(
      name = "Test Project",
      aspectRatio = AspectRatio.RATIO_9_16,
      videoClips = listOf(
        VideoClip(id = "c1", uri = "uri1", title = "Clip 1", sourceDurationMs = 4000L, trimStartMs = 0L, trimEndMs = 4000L, speed = 1.0f),
        VideoClip(id = "c2", uri = "uri2", title = "Clip 2", sourceDurationMs = 6000L, trimStartMs = 0L, trimEndMs = 6000L, speed = 2.0f)
      )
    )
    assertEquals(7000L, project.totalDurationMs)
    assertEquals(4, project.tracks.size)
  }
}
