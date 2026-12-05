package com.twooooooh.interpreter.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** One key standing for several letters (the "\u0263 for G and t" case). */
class SharedKeysTest {
    private val demon = CipherLanguage.DEMON
    private val gamma = "\u0263"   // the built-in key of G

    private fun tAlsoGamma(): KeymapState = KeymapState().addKey(demon, 't', gamma).state

    @Test
    fun theFirstLetterWinsAndTheOthersAreFurtherMeanings() {
        val s = tAlsoGamma()
        // gamma is G's FIRST key but only t's second key -> G first
        assertEquals(listOf('G', 't'), s.lettersOf(demon, gamma))
        val t = s.tables(demon)
        assertEquals("G", Interpreter.decode(gamma, t))
        val token = Interpreter.tokenize(gamma, t).single()
        assertEquals("G", token.letter)
        assertEquals(listOf("t"), token.alternates)
        assertTrue(Interpreter.hasAmbiguity("hello $gamma", t))
        assertFalse(Interpreter.hasAmbiguity("hello", t))
    }

    @Test
    fun whenBothHaveItAsFirstKeyTheCapitalLetterComesFirst() {
        var s = KeymapState().clearLetter(demon, 't')
        s = s.addKey(demon, 't', gamma).state            // now the FIRST key of t as well
        assertEquals(listOf('G', 't'), s.lettersOf(demon, gamma))
        val cell = Interpreter.readWords("${gamma}ab", s.tables(demon)).lines[0][0].cells[0]
        assertEquals("G", cell.text)
        assertEquals(listOf("t"), cell.alternates)
    }

    @Test
    fun theFirstKeyBeatsACapitalLetter() {
        // t has it as first key, G only as second key -> t first although G is a capital
        var s = KeymapState().clearLetter(demon, 't')
        s = s.addKey(demon, 't', "@@").state
        s = s.makePrimary(demon, 't', 0)
        s = s.addKey(demon, 'G', "@@").state             // second key of G, first key of t
        assertEquals(listOf('t', 'G'), s.lettersOf(demon, "@@"))
    }

    @Test
    fun severalMeaningsKeepTheirOrderAndEncodingStaysUnique() {
        var s = tAlsoGamma()
        s = s.addKey(demon, 'x', gamma).state
        assertEquals(listOf('G', 't', 'x'), s.lettersOf(demon, gamma))
        val t = s.tables(demon)
        assertEquals(listOf("t", "x"), Interpreter.tokenize(gamma, t).single().alternates)
        assertEquals("\u0263", Interpreter.encode("G", t))             // G still encodes to its first key
        assertEquals("\u0434", Interpreter.encode("d", t))             // untouched letters unchanged
    }

    @Test
    fun wordsShowEveryLetterWithItsFurtherMeanings() {
        val t = tAlsoGamma().tables(demon)
        val word = Interpreter.readWords("$gamma\u0449\u0449", t).lines[0][0]    // gamma + m + m
        assertEquals("Gmm", word.decoded)
        assertTrue(word.hasAlternates)
        assertEquals(listOf(listOf("t"), emptyList(), emptyList()), word.cells.map { it.alternates })
    }

    @Test
    fun wordsPutBackTogetherEqualTheNormalDecode() {
        val t = tAlsoGamma().tables(demon)
        val input = "$gamma\u00F1 \u0434\n\n\u0394\u00F1 q  \u65E5"
        val layout = Interpreter.readWords(input, t)
        assertEquals(3, layout.lines.size)
        assertTrue(layout.lines[1].isEmpty())
        val joined = layout.lines.joinToString("\n") { line -> line.joinToString(" ") { it.decoded } }
        assertEquals(Interpreter.decode(input.replace("  ", " "), t), joined)
        assertEquals("[1]", layout.lines[0][0].cells[1].text)          // unknown symbols numbered over the whole text
        assertEquals("[2]", layout.lines[2][2].cells[0].text)
    }

    @Test
    fun hugeTextsAreCutOff() {
        val t = tAlsoGamma().tables(demon)
        val layout = Interpreter.readWords("$gamma ".repeat(1000), t, maxWords = 50)
        assertTrue(layout.truncated)
        assertEquals(50, layout.lines.sumOf { it.size })
        assertFalse(Interpreter.readWords("$gamma $gamma", t).truncated)
    }

    @Test
    fun savedAndRestoredMapsKeepSharedKeys() {
        val s = tAlsoGamma()
        val back = KeymapJson.parse(KeymapJson.export(s, listOf(demon))) as KeymapImport.Success
        assertTrue(back.warnings.isEmpty())
        assertEquals(s.lettersOf(demon, gamma), KeymapState().importMaps(back.maps).lettersOf(demon, gamma))
        assertEquals(s, KeymapCodec.decode(KeymapCodec.encode(s)))
    }

    // The user's own map (from their backup): J = "\u0245", V = "\u041B", Y = "\u03BB", "\u039B", "\u041B"
    // so "\u041B" is V's first key and Y's third key.
    private fun userMap(): KeymapState {
        val table = DefaultKeys.of(demon).toMutableMap()
        table['J'] = listOf("\u0245")
        table['V'] = listOf("\u041B")
        table['Y'] = listOf("\u03BB", "\u039B", "\u041B")
        return KeymapState().importMaps(mapOf(demon to table))
    }

    @Test
    fun keyNReadsTheTextAsIfWrittenWithEveryLettersNthKey() {
        val s = userMap()
        val t = s.tables(demon)
        assertEquals(listOf('V', 'Y'), s.lettersOf(demon, "\u041B"))
        // lambda = Y's 1st key, Lambda = Y's 2nd key, Cyrillic El = V's 1st key and Y's 3rd key
        val input = "\u03BB\u039B\u041B"
        assertEquals("YYV", Interpreter.decode(input, t))
        assertEquals("YYV", Interpreter.decodeReading(input, t, 0))     // Key 1
        assertEquals("YYV", Interpreter.decodeReading(input, t, 1))     // Key 2: nothing is a 2nd key of another letter
        assertEquals("YYY", Interpreter.decodeReading(input, t, 2))     // Key 3: El is Y's 3rd key
        val readings = Interpreter.readings(input, t)
        assertEquals(listOf(0, 2), readings.map { it.index })           // Key 2 would repeat Key 1, so it is skipped
        assertEquals(listOf("YYV", "YYY"), readings.map { it.text })
    }

    @Test
    fun readingsAreAlwaysDecodedTextAndKeyOneIsTheNormalDecode() {
        val t = userMap().tables(demon)
        for (input in listOf("\u041B", "\u041B\u0434 \u03BB", "\u00F1 \u041B", "hello")) {
            val all = Interpreter.readings(input, t)
            assertEquals(Interpreter.decode(input, t), all[0].text)
            assertEquals(0, all[0].index)
        }
        assertEquals(1, Interpreter.readings("\u0434\u0449 hello", t).size)   // nothing ambiguous -> one reading
        assertEquals("V", Interpreter.decodeReading("\u041B", t, 0))
        assertEquals("Y", Interpreter.decodeReading("\u041B", t, 2))
    }

    @Test
    fun mixedPicksAnyMeaning() {
        val t = userMap().tables(demon)
        val seen = HashSet<String>()
        for (seed in 1L..20L) seen.add(Interpreter.decodeMixed("\u041B\u041B\u041B\u041B", t, seed))
        assertTrue(seen.size > 1)
        for (text in seen) assertTrue(text.all { it == 'V' || it == 'Y' })
    }

    @Test
    fun savedInterpretSessionNamesTheReadingsByKeyNumber() {
        val t = userMap().tables(demon)
        val readings = Interpreter.readings("\u041B", t)           // Key 1 and Key 3
        val plan = SessionPlanner.plan(
            demon, Mode.INTERPRET, "\u041B", readings[0].text, t, java.util.Date(0L),
            readings.drop(1).map { it.text }, 2, "output(NORMAL)", readings.drop(1).map { it.index + 1 },
        )
        assertEquals(
            listOf("input(DEMON).txt", "output(NORMAL).txt", "output(NORMAL)-key3.txt", "MISSING.txt"),
            plan.files.map { it.name },
        )
        assertEquals("Y", plan.files[2].content)
    }

    @Test
    fun symbolSharedAtTheSameKeyNumberStillShowsBothLetters() {
        // Cyrillic Ze is M's 2nd key AND W's 2nd key; Ghe-bar is G's 1st key and T's 4th key
        val table = DefaultKeys.of(demon).toMutableMap()
        table['M'] = listOf("\u03A3", "\u0417")
        table['W'] = listOf("\u0292", "\u0417")
        table['G'] = listOf("\u04AE")
        table['T'] = listOf("\u03B3", "\u04AE")
        val t = KeymapState().importMaps(mapOf(demon to table)).tables(demon)
        val input = "\u0417 \u04AE"
        assertEquals("M G", Interpreter.decode(input, t))
        assertEquals("W T", Interpreter.decodeChoice(input, t, 2))
        assertEquals(listOf("M G", "M T", "W T"), Interpreter.readings(input, t).map { it.text })
    }
}
