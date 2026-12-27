package xyz.x91m0n.oxsong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.x91m0n.oxsong.data.scanner.LrcParser

class LrcParserTest {

    @Test
    fun parsesSyncedTimestampsAndMultiTags() {
        val raw = """
            [ti:Пустой вокзал]
            [00:10.50]Первая строка
            [00:20.00][00:40.25]Припев
            [00:30.123]Вторая строка
        """.trimIndent()

        val lines = LrcParser.parse(raw)
        assertEquals(4, lines.size)
        assertTrue(lines.all { it.isSynced })
        assertEquals(10_500L, lines[0].timeMs)
        assertEquals(20_000L, lines[1].timeMs)
        assertEquals("Припев", lines[1].text)
        assertEquals(30_123L, lines[2].timeMs)
        assertEquals(40_250L, lines[3].timeMs)
    }

    @Test
    fun parsesEnhancedLrcWordTimestamps() {
        val raw = "[00:10.00]<00:10.00>Hello <00:10.60>karaoke <00:11.20>world"
        val lines = LrcParser.parse(raw)
        assertEquals(1, lines.size)
        val line = lines.first()
        assertEquals("Hello karaoke world", line.text)
        assertEquals(3, line.words.size)
        assertEquals(10_000L, line.words[0].startMs)
        assertEquals(10_600L, line.words[1].startMs)
        assertEquals(11_200L, line.words[2].startMs)
        assertEquals(0, LrcParser.findActiveWordIndex(line, 10_200L))
        assertEquals(1, LrcParser.findActiveWordIndex(line, 10_800L))
        assertEquals(2, LrcParser.findActiveWordIndex(line, 11_500L))
    }

    @Test
    fun synthesizesWordTimingsForStandardLineLrc() {
        val raw = """
            [00:05.00]Один два три четыре
            [00:09.00]Следующая строка
        """.trimIndent()
        val lines = LrcParser.parse(raw)
        assertEquals(4, lines[0].words.size)
        assertTrue(lines[0].words.first().startMs == 5_000L)
        assertTrue(lines[0].words.last().endMs < 9_000L)
        val idx = LrcParser.findActiveWordIndex(lines[0], 6_500L)
        assertTrue(idx in 0..3)
    }

    @Test
    fun respectsOffsetTag() {
        val raw = """
            [offset:500]
            [00:05.00]Line
        """.trimIndent()
        val lines = LrcParser.parse(raw)
        assertEquals(1, lines.size)
        assertEquals(4_500L, lines[0].timeMs)
    }

    @Test
    fun binarySearchFindsActiveLine() {
        val lines = LrcParser.parse(
            """
            [00:05.00]A
            [00:12.00]B
            [00:25.00]C
            """.trimIndent()
        )
        assertEquals(-1, LrcParser.findActiveLineIndex(lines, 1_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(lines, 5_000L))
        assertEquals(1, LrcParser.findActiveLineIndex(lines, 18_000L))
        assertEquals(2, LrcParser.findActiveLineIndex(lines, 60_000L))
    }

    @Test
    fun plainTextFallbackWhenNoTimestamps() {
        val lines = LrcParser.parse("Hello world\nSecond line")
        assertEquals(2, lines.size)
        assertFalse(lines[0].isSynced)
    }
}
