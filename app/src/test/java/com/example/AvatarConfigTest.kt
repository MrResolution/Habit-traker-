package com.example

import com.example.data.AvatarCatalog
import com.example.data.AvatarConfig
import com.example.data.AvatarPalettes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AvatarConfigTest {

    @Test
    fun encodeDecodeRoundTrips() {
        val config = AvatarConfig(
            body = 2, head = 3, eyes = 5, brows = 2, mouth = 4, hair = 9, facialHair = 1,
            outfit = 7, accessory = 3, skinTone = 6, hairColor = 10, outfitColor = 8, background = 7
        )
        assertEquals(config, AvatarConfig.decode(config.encode()))
    }

    @Test
    fun decodeRejectsLegacyAndGarbage() {
        assertNull(AvatarConfig.decode(null))
        assertNull(AvatarConfig.decode(""))
        assertNull(AvatarConfig.decode("3")) // legacy photoUrl index
        assertNull(AvatarConfig.decode("v1:hx"))
        assertNull(AvatarConfig.decode("v1:h-1"))
        assertNull(AvatarConfig.decode("v2:h1"))
    }

    @Test
    fun decodeFillsMissingFieldsAndClampsColours() {
        val decoded = AvatarConfig.decode("v1:h2.s999")!!
        assertEquals(2, decoded.head)
        assertEquals(AvatarConfig().eyes, decoded.eyes)
        assertEquals(AvatarPalettes.skin.lastIndex, decoded.skinTone)
    }

    @Test
    fun randomStaysInsideInstalledArt() {
        val catalog = AvatarCatalog(
            bodies = 1, heads = 2, eyes = 3, brows = 1, mouths = 2,
            hairs = 4, facialHairs = 2, outfits = 3, accessories = 2
        )
        val rng = Random(42)
        repeat(500) {
            val c = AvatarConfig.random(catalog, rng)
            assertEquals(1, c.body)
            assertTrue(c.head in 1..2)
            assertTrue(c.eyes in 1..3)
            assertTrue(c.hair in 0..4)
            assertTrue(c.facialHair in 0..2)
            assertTrue(c.accessory in 0..2)
            assertTrue(c.outfit in 1..3)
            assertEquals(c, AvatarConfig.decode(c.encode()))
        }
    }
}
