package com.example.data

import kotlin.random.Random

/**
 * A layered, customizable avatar. Each field picks a style number for one art layer
 * (see docs/avatar-art-spec.md) or a colour from one of the palettes below.
 * Style 0 means "none" for the optional parts (hair, facial hair, accessory).
 */
data class AvatarConfig(
    val body: Int = 1,
    val head: Int = 1,
    val eyes: Int = 1,
    val brows: Int = 1,
    val mouth: Int = 1,
    val hair: Int = 1,
    val facialHair: Int = 0,
    val outfit: Int = 1,
    val accessory: Int = 0,
    val skinTone: Int = 2,
    val hairColor: Int = 1,
    val outfitColor: Int = 0,
    val background: Int = 0
) {
    /** Compact, stable text form stored in SharedPreferences and Firestore. */
    fun encode(): String = buildString {
        append(VERSION_PREFIX)
        append(FIELDS.joinToString(".") { (key, get) -> "$key${get(this@AvatarConfig)}" })
    }

    companion object {
        private const val VERSION_PREFIX = "v1:"

        private val FIELDS: List<Pair<String, (AvatarConfig) -> Int>> = listOf(
            "y" to { it.body },
            "h" to { it.head },
            "e" to { it.eyes },
            "b" to { it.brows },
            "m" to { it.mouth },
            "r" to { it.hair },
            "f" to { it.facialHair },
            "o" to { it.outfit },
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
                body = values['y'] ?: d.body,
                head = values['h'] ?: d.head,
                eyes = values['e'] ?: d.eyes,
                brows = values['b'] ?: d.brows,
                mouth = values['m'] ?: d.mouth,
                hair = values['r'] ?: d.hair,
                facialHair = values['f'] ?: d.facialHair,
                outfit = values['o'] ?: d.outfit,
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
            return AvatarConfig(
                body = pick(catalog.bodies, false),
                head = pick(catalog.heads, false),
                eyes = pick(catalog.eyes, false),
                brows = pick(catalog.brows, false),
                mouth = pick(catalog.mouths, false),
                hair = pick(catalog.hairs, true),
                facialHair = if (random.nextInt(4) == 0) pick(catalog.facialHairs, true) else 0,
                outfit = pick(catalog.outfits, false),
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
    val bodies: Int = 0,
    val heads: Int = 0,
    val eyes: Int = 0,
    val brows: Int = 0,
    val mouths: Int = 0,
    val hairs: Int = 0,
    val facialHairs: Int = 0,
    val outfits: Int = 0,
    val accessories: Int = 0
) {
    /** The minimum art needed to draw a layered avatar at all. */
    val isInstalled: Boolean get() = bodies > 0 && heads > 0 && eyes > 0 && mouths > 0
}

/** Colours (ARGB) the greyscale layers are tinted with. */
object AvatarPalettes {
    val skin: List<Long> = listOf(
        0xFFFFE0C7, 0xFFF6CBA8, 0xFFE8B48A, 0xFFD39A6A,
        0xFFB07A4F, 0xFF8D5A3B, 0xFF6B4129, 0xFF4A2C1D
    )
    val hair: List<Long> = listOf(
        0xFF1E1A19, 0xFF4A2F22, 0xFF7A4B2A, 0xFFB5793F, 0xFFE6C27A,
        0xFFB8452E, 0xFFBDBDBD, 0xFFF2F2F2, 0xFF7C4DFF, 0xFF2EC4B6, 0xFFFF6FAE
    )
    val outfit: List<Long> = listOf(
        0xFF7C4DFF, 0xFF3D7BFF, 0xFF2EC4B6, 0xFF4CAF50, 0xFFFFB020,
        0xFFFF6B4A, 0xFFE91E63, 0xFF37474F, 0xFFF5F5F5
    )
    val background: List<Long> = listOf(
        0xFFE9E3FF, 0xFFDDEBFF, 0xFFD7F5F0, 0xFFFFF0D6, 0xFFFFE1E6,
        0xFFE6F4D9, 0xFF2B2440, 0xFF1C2B3A
    )
}
