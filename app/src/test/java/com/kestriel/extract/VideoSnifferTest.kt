package com.kestriel.extract

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoSnifferTest {
    @Test
    fun looksLikeMedia_acceptsCommonExtensions() {
        assertTrue(VideoSniffer.looksLikeMedia("https://cdn.example/a/b.mp4"))
        assertTrue(VideoSniffer.looksLikeMedia("https://cdn.example/stream.m3u8?token=1"))
        assertTrue(VideoSniffer.looksLikeMedia("https://cdn.example/clip.webm"))
    }

    @Test
    fun looksLikeMedia_rejectsNonHttpsAndNonMedia() {
        assertFalse(VideoSniffer.looksLikeMedia("http://cdn.example/a.mp4"))
        assertFalse(VideoSniffer.looksLikeMedia("https://cdn.example/index.html"))
        assertFalse(VideoSniffer.looksLikeMedia(""))
    }

    @Test
    fun looksLikeMedia_acceptsKnownCdns() {
        assertTrue(VideoSniffer.looksLikeMedia("https://video.twimg.com/ext_tw_video/1/pu/vid/720x1280/x.mp4"))
        assertTrue(VideoSniffer.looksLikeMedia("https://r1---sn-xx.googlevideo.com/videoplayback?id=1"))
    }
}
