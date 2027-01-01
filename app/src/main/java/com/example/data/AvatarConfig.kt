package com.example.data

import kotlin.random.Random

/**
 * A layered, customizable avatar. Each field picks a style number for one art layer
 * (see docs/avatar-art.md) or a colour from one of the palettes below.
 * Style 0 means "none" for the optional parts (hair, facial hair, headwear, accessory).
 */
data class AvatarConfig(
    val head: Int = 1,
    val eyes: Int = 1,
    val brows: Int = 1,
    val mouth: Int = 1,
    val hair: Int = 7,
    val facialHair: Int = 0,
    val outfit: Int = 1,
    val headwear: Int = 0,
    val accessory: Int = 0,
    val skinTone: Int = 0,
    val hairColor: Int = 0,
    val outfitColor: Int = 0,
    val background: Int = 0
) {
    /** Compact, stable text form stored in SharedPreferences and Firestore. */
    fun encode(): String = buildString {
        append(VERSION_PREFIX)
        append(FIELDS.joinToString(".") { (key, get) -> "$key${get(this@AvatarConfig)}" })
    }

    /**
     * This avatar with every style number inside [catalog], so avatars saved with
     * other art still draw. Numbers past the end wrap around.
     */
    fun fitTo(catalog: AvatarCatalog): AvatarConfig {
        fun wrap(style: Int, count: Int) = if (style < 1 || count < 1) 1 else (style - 1) % count + 1
        fun wrapOrNone(style: Int, count: Int) = if (style < 1 || count < 1) 0 else wrap(style, count)
        return copy(
            head = wrap(head, catalog.heads),
            eyes = wrap(eyes, catalog.eyes),
            brows = wrap(brows, catalog.brows),
            mouth = wrap(mouth, catalog.mouths),
            hair = wrapOrNone(hair, catalog.hairs),
            facialHair = wrapOrNone(facialHair, catalog.facialHairs),
            outfit = wrap(outfit, catalog.outfits),
            headwear = wrapOrNone(headwear, catalog.headwears),
            accessory = wrapOrNone(accessory, catalog.accessories)
        )
    }

    companion object {
        /** The headwear style that covers hair and ears. */
        const val HEADWEAR_SCARF = 3

        private const val VERSION_PREFIX = "v1:"

        private val FIELDS: List<Pair<String, (AvatarConfig) -> Int>> = listOf(
            "h" to { it.head },
            "e" to { it.eyes },
            "b" to { it.brows },
            "m" to { it.mouth },
            "r" to { it.hair },
            "f" to { it.facialHair },
            "o" to { it.outfit },
            "w" to { it.headwear },
            "a" to { it.accessory },
            "s" to { it.skinTone },
            "c" to { it.hairColor },
            "k" to { it.outfitColor },
            "g" to { it.background }
        )

        /** Parses [encode] output. Returns null for blank, unknown or malformed text. */
        fun decode(text: String?): AvatarConfig? {
            if (text.isNullOrBlank() || !text.startsWith(VERSION_PREFIX)) return null
            val values = HashMap<Char, Int>()
            for (token in text.removePrefix(VERSION_PREFIX).split('.')) {
                if (token.length < 2) return null
                val value = token.substring(1).toIntOrNull() ?: return null
                if (value < 0 || value > 999) return null
                values[token[0]] = value
            }
            val d = AvatarConfig()
            return AvatarConfig(
                head = values['h'] ?: d.head,
                eyes = values['e'] ?: d.eyes,
                brows = values['b'] ?: d.brows,
                mouth = values['m'] ?: d.mouth,
                hair = values['r'] ?: d.hair,
                facialHair = values['f'] ?: d.facialHair,
                outfit = values['o'] ?: d.outfit,
                headwear = values['w'] ?: d.headwear,
                accessory = values['a'] ?: d.accessory,
                skinTone = (values['s'] ?: d.skinTone).coerceIn(0, AvatarPalettes.skin.lastIndex),
                hairColor = (values['c'] ?: d.hairColor).coerceIn(0, AvatarPalettes.hair.lastIndex),
                outfitColor = (values['k'] ?: d.outfitColor).coerceIn(0, AvatarPalettes.outfit.lastIndex),
                background = (values['g'] ?: d.background).coerceIn(0, AvatarPalettes.background.lastIndex)
            )
        }

        /** A random avatar using only styles the installed art actually has. */
        fun random(catalog: AvatarCatalog, random: Random = Random.Default): AvatarConfig {
            fun pick(count: Int, allowNone: Boolean): Int = when {
                count <= 0 -> if (allowNone) 0 else 1
                allowNone -> random.nextInt(0, count + 1)
                else -> random.nextInt(1, count + 1)
            }
            val headwear = if (random.nextInt(4) == 0) pick(catalog.headwears, true) else 0
            return AvatarConfig(
                head = pick(catalog.heads, false),
                eyes = pick(catalog.eyes, false),
                brows = pick(catalog.brows, false),
                mouth = pick(catalog.mouths, false),
                hair = pick(catalog.hairs, true),
                facialHair = if (headwear != HEADWEAR_SCARF && random.nextInt(4) == 0) pick(catalog.facialHairs, true) else 0,
                outfit = pick(catalog.outfits, false),
                headwear = headwear,
                accessory = if (random.nextInt(3) == 0) pick(catalog.accessories, true) else 0,
                skinTone = random.nextInt(AvatarPalettes.skin.size),
                hairColor = random.nextInt(AvatarPalettes.hair.size),
                outfitColor = random.nextInt(AvatarPalettes.outfit.size),
                background = random.nextInt(AvatarPalettes.background.size)
            )
        }
    }
}

/** How many styles of each part the installed art provides. */
data class AvatarCatalog(
    val heads: Int = 0,
    val eyes: Int = 0,
    val brows: Int = 0,
    val mouths: Int = 0,
    val hairs: Int = 0,
    val facialHairs: Int = 0,
    val outfits: Int = 0,
    val headwears: Int = 0,
    val accessories: Int = 0
) {
    /** The minimum art needed to draw a layered avatar at all. */
    val isInstalled: Boolean get() = heads > 0 && eyes > 0 && mouths > 0
}

/** Colours (ARGB) the white layers are tinted with. The first of each matches the classic avatars. */
object AvatarPalettes {
    val skin: List<Long> = listOf(
        0xFFF47272, 0xFFFFDCC4, 0xFFF6C3A0, 0xFFE3A577,
        0xFFC68650, 0xFFA26042, 0xFF7D4A32, 0xFF5A3425
    )
    val hair: List<Long> = listOf(
        0xFF28213F, 0xFFA23636, 0xFF7E4E18, 0xFF4A2F22, 0xFFC98A3C, 0xFFEBC673,
        0xFFB9B7C4, 0xFFF4F1EC, 0xFF6C4AD8, 0xFF1F9E94, 0xFFE8609A
    )
    val outfit: List<Long> = listOf(
        0xFF257E7E, 0xFF24426C, 0xFFB43C3C, 0xFF6C4AD8, 0xFF3F8F52,
        0xFFE07B39, 0xFFD6578A, 0xFF4B4A5E, 0xFFF1EDE4
    )
    val background: List<Long> = listOf(
        0xFFFFC9AD, 0xFFE4DCFF, 0xFFCFE4FF, 0xFFC9EFE6, 0xFFFFE7B8,
        0xFFDDEFC8, 0xFFB3B0B6, 0xFF4A4378
    )
}
