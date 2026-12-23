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
            head = 3, eyes = 5, brows = 2, mouth = 4, hair = 9, facialHair = 1,
            outfit = 7, headwear = 2, accessory = 3, skinTone = 6, hairColor = 10, outfitColor = 8, background = 7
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
    fun avatarsSavedWithOtherArtStillFit() {
        val catalog = AvatarCatalog(
            heads = 3, eyes = 2, brows = 2, mouths = 4,
            hairs = 8, facialHairs = 2, outfits = 6, headwears = 3, accessories = 4
        )
        // Saved by the first version of the avatars, which had more styles and a body part.
        val old = AvatarConfig.decode("v1:y1.h4.e6.b4.m6.r10.f4.o8.a6.s7.c10.k8.g7")!!.fitTo(catalog)
        assertEquals(listOf(1, 2, 2, 2, 2, 2, 2, 2), listOf(old.head, old.eyes, old.brows, old.mouth, old.hair, old.facialHair, old.outfit, old.accessory))
        assertEquals(0, old.headwear)
        // Zero is only "none" for optional parts.
        val zero = AvatarConfig(head = 0, hair = 0, outfit = 0).fitTo(catalog)
        assertEquals(listOf(1, 0, 1), listOf(zero.head, zero.hair, zero.outfit))
    }

    @Test
    fun randomStaysInsideInstalledArt() {
        val catalog = AvatarCatalog(
            heads = 2, eyes = 3, brows = 1, mouths = 2,
            hairs = 4, facialHairs = 2, outfits = 3, headwears = 3, accessories = 2
        )
        val rng = Random(42)
        repeat(500) {
            val c = AvatarConfig.random(catalog, rng)
            assertTrue(c.head in 1..2)
            assertTrue(c.eyes in 1..3)
            assertTrue(c.hair in 0..4)
            assertTrue(c.facialHair in 0..2)
            assertTrue(c.accessory in 0..2)
            assertTrue(c.outfit in 1..3)
            assertTrue(c.headwear in 0..3)
            if (c.headwear == AvatarConfig.HEADWEAR_SCARF) assertEquals(0, c.facialHair)
            assertEquals(c, c.fitTo(catalog))
            assertEquals(c, AvatarConfig.decode(c.encode()))
        }
    }
}
