package com.example.ui.avatar

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.scale
import com.example.data.AvatarCatalog
import com.example.data.AvatarConfig
import com.example.data.AvatarPalettes
import com.example.ui.screens.getAvatarDrawableRes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Base of the neck, where the head tilts, and the ears, where back hair hangs from. */
private val NeckPivot = TransformOrigin(0.52f, 0.75f)
private val HairPivot = TransformOrigin(0.52f, 0.41f)
private val BottomCentre = TransformOrigin(0.5f, 1f)

/**
 * Finds the avatar art layers installed under res/drawable-nodpi by name
 * (see docs/avatar-art.md) and counts how many styles each part has.
 */
object AvatarArt {
    @Volatile private var cachedCatalog: AvatarCatalog? = null
    private val idCache = HashMap<String, Int>()

    /**
     * Decoded layers, shared by every avatar on screen: full size (640 px) for large
     * avatars, smoothly scaled to 256 px for thumbnails and lists.
     */
    private val bitmaps = object : android.util.LruCache<Long, ImageBitmap>(40 * 1024 * 1024) {
        override fun sizeOf(key: Long, value: ImageBitmap) = value.width * value.height * 4
    }

    fun bitmap(context: Context, resId: Int, highRes: Boolean): ImageBitmap {
        val key = (resId.toLong() shl 1) or (if (highRes) 1L else 0L)
        bitmaps.get(key)?.let { return it }
        val options = android.graphics.BitmapFactory.Options().apply {
            inScaled = false
        }
        val full = android.graphics.BitmapFactory.decodeResource(context.resources, resId, options)
        val decoded = (if (highRes) full else full.scale(LOW_RES_PX, LOW_RES_PX)).asImageBitmap()
        bitmaps.put(key, decoded)
        return decoded
    }

    @SuppressLint("DiscouragedApi") // Layer files are discovered by name so new art needs no code change.
    fun resId(context: Context, name: String): Int = synchronized(idCache) {
        idCache.getOrPut(name) {
            context.resources.getIdentifier(name, "drawable", context.packageName)
        }
    }

    fun catalog(context: Context): AvatarCatalog = cachedCatalog ?: run {
        fun count(prefix: String, suffix: String = ""): Int {
            var n = 0
            while (n < 99 && resId(context, "$prefix${n + 1}$suffix") != 0) n++
            return n
        }
        AvatarCatalog(
            heads = count("avatar_head_"),
            eyes = count("avatar_eyes_", "_open"),
            brows = count("avatar_brows_"),
            mouths = count("avatar_mouth_"),
            hairs = count("avatar_hair_front_"),
            facialHairs = count("avatar_facial_hair_"),
            outfits = count("avatar_outfit_"),
            headwears = count("avatar_headwear_"),
            accessories = count("avatar_accessory_")
        ).also { cachedCatalog = it }
    }

    /** Resource ids for each layer of [config]; 0 means "draw nothing". */
    fun layers(context: Context, requested: AvatarConfig): AvatarLayers {
        val config = requested.fitTo(catalog(context))
        val scarf = config.headwear == AvatarConfig.HEADWEAR_SCARF
        // A headscarf covers the hair and the ears (earrings are accessories 3 and up).
        val hair = if (scarf) 0 else config.hair
        // Every hairstyle has a second version that fits under the cap and beanie.
        val underHat = if (config.headwear > 0 && !scarf) "_hat" else ""
        val accessory = if (scarf && config.accessory >= FIRST_EARRING) 0 else config.accessory
        val headwear = optional(context, config.headwear) { "avatar_headwear_$it" }
        fun id(name: String) = resId(context, name)
        val eyesOpen = id("avatar_eyes_${config.eyes}_open")
        val mouth = id("avatar_mouth_${config.mouth}")
        return AvatarLayers(
            hairBack = optional(context, hair) { "avatar_hair_back_$it$underHat" },
            outfit = id("avatar_outfit_${config.outfit}"),
            outfitTrim = id("avatar_outfit_${config.outfit}_trim"),
            head = id("avatar_head_${config.head}"),
            facialHair = optional(context, config.facialHair) { "avatar_facial_hair_$it" },
            mouth = mouth,
            mouthBig = id("avatar_mouth_big").takeIf { it != 0 } ?: mouth,
            eyesOpen = eyesOpen,
            eyesClosed = id("avatar_eyes_${config.eyes}_closed").takeIf { it != 0 } ?: eyesOpen,
            brows = id("avatar_brows_${config.brows}"),
            hairFront = optional(context, hair) { "avatar_hair_front_$it$underHat" },
            hat = if (scarf) 0 else headwear,
            scarf = if (scarf) headwear else 0,
            accessory = optional(context, accessory) { "avatar_accessory_$it" }
        )
    }

    private fun optional(context: Context, style: Int, name: (Int) -> String) =
        if (style > 0) resId(context, name(style)) else 0

    private const val FIRST_EARRING = 3
    private const val LOW_RES_PX = 256
}

data class AvatarLayers(
    val hairBack: Int, val outfit: Int, val outfitTrim: Int, val head: Int, val facialHair: Int,
    val mouth: Int, val mouthBig: Int, val eyesOpen: Int, val eyesClosed: Int,
    val brows: Int, val hairFront: Int, val hat: Int, val scarf: Int,
    val accessory: Int
)

private fun Context.animationsDisabled(): Boolean =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/**
 * The avatar shown everywhere in the app. Draws the layered, animated avatar when
 * [encodedConfig] is set and the art is installed; otherwise the legacy picture
 * ([legacyIndex] 1–9, or one picked from [fallbackSeed]).
 *
 * @param celebrateKey change this value to play the celebrate animation once.
 */
@Composable
fun AvatarView(
    encodedConfig: String?,
    legacyIndex: Int?,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    animated: Boolean = true,
    celebrateKey: Int = 0,
    fallbackSeed: String = "",
    contentDescription: String? = null,
    onClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val config = remember(encodedConfig) { AvatarConfig.decode(encodedConfig) }
    val hasArt = remember { AvatarArt.catalog(context).isInstalled }

    if (config != null && hasArt) {
        LayeredAvatar(
            config = config,
            modifier = modifier.size(size),
            highRes = size > 96.dp,
            animated = animated,
            celebrateKey = celebrateKey,
            contentDescription = contentDescription,
            onClick = onClick
        )
    } else {
        val index = legacyIndex?.takeIf { it in 1..9 }
            ?: ((kotlin.math.abs(fallbackSeed.ifEmpty { "User" }.hashCode()) % 9) + 1)
        val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        Image(
            painter = painterResource(id = getAvatarDrawableRes(index)),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .then(clickModifier)
        )
    }
}

/**
 * Stacks the art layers for [config] and animates them: breathing, a head bob and
 * tilt around the neck, lagging hair sway, random blinks, and a bounce with a big
 * smile on tap or whenever [celebrateKey] changes.
 */
@Composable
fun LayeredAvatar(
    config: AvatarConfig,
    modifier: Modifier = Modifier,
    highRes: Boolean = true,
    animated: Boolean = true,
    celebrateKey: Int = 0,
    contentDescription: String? = null,
    onClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val layers = remember(config) { AvatarArt.layers(context, config) }
    val motion = animated && remember { !context.animationsDisabled() }
    val scope = rememberCoroutineScope()

    val skin = Color(AvatarPalettes.skin[config.skinTone])
    val hair = Color(AvatarPalettes.hair[config.hairColor])
    val outfit = Color(AvatarPalettes.outfit[config.outfitColor])
    val background = Color(AvatarPalettes.background[config.background])

    // Idle loop: one phase drives breathing, bob and sway (read in draw, no recomposition).
    val phase: State<Float> = if (motion) {
        rememberInfiniteTransition(label = "avatarIdle").animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "avatarPhase"
        )
    } else remember { mutableStateOf(0f) }

    var eyesClosed by remember { mutableStateOf(false) }
    if (motion) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(Random.nextLong(2200, 5200))
                eyesClosed = true; delay(110); eyesClosed = false
                if (Random.nextInt(6) == 0) { delay(140); eyesClosed = true; delay(100); eyesClosed = false }
            }
        }
    }

    val bounce = remember { Animatable(0f) }
    var bigMouth by remember { mutableStateOf(false) }
    var localCelebrations by remember { mutableIntStateOf(0) }
    LaunchedEffect(celebrateKey, localCelebrations) {
        if ((celebrateKey == 0 && localCelebrations == 0) || !motion) return@LaunchedEffect
        bigMouth = true
        repeat(2) {
            bounce.animateTo(1f, tween(170))
            bounce.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow))
        }
        delay(400)
        bigMouth = false
    }

    val tapModifier = when {
        onClick != null -> Modifier.clickable(onClick = { onClick() })
        motion -> Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) { scope.launch { localCelebrations++ } }
        else -> Modifier
    }

    // The head and everything on it bob and tilt around the base of the neck.
    val headMotion = Modifier.fillMaxSize().graphicsLayer {
        val t = phase.value
        rotationZ = sin(t) * 2f
        translationY = sin(t * 2) * size.height * 0.005f
        transformOrigin = NeckPivot
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(background)
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)
            .then(tapModifier)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val b = bounce.value
                    // Stretches up from the bottom edge so the shoulders never leave the circle.
                    scaleX = 1f + b.coerceAtLeast(0f) * 0.03f
                    scaleY = 1f + b.coerceAtLeast(0f) * 0.08f
                    transformOrigin = BottomCentre
                }
        ) {
            Box(headMotion) {
                // Back hair hangs from ear height and sways a beat after the head.
                Layer(highRes, layers.hairBack, hair, Modifier.graphicsLayer {
                    rotationZ = -sin(phase.value - 0.7f) * 1.3f
                    transformOrigin = HairPivot
                })
                Layer(highRes, layers.head, skin)
                Layer(highRes, layers.facialHair, hair)
                Layer(highRes, if (bigMouth) layers.mouthBig else layers.mouth, null)
                Layer(highRes, if (eyesClosed) layers.eyesClosed else layers.eyesOpen, null)
                Layer(highRes, layers.brows, hair, Modifier.graphicsLayer {
                    translationY = -bounce.value * size.height * 0.012f
                })
                Layer(highRes, layers.hairFront, hair)
                Layer(highRes, layers.hat, null)
                Layer(highRes, layers.accessory, null)
            }
            // Clothes cover the base of the neck and breathe from the bottom edge.
            Box(Modifier.fillMaxSize().graphicsLayer {
                val breath = (sin(phase.value * 2) + 1f) / 2f
                scaleY = 1f + breath * 0.018f
                scaleX = 1f + breath * 0.008f
                transformOrigin = BottomCentre
            }) {
                Layer(highRes, layers.outfit, outfit)
                Layer(highRes, layers.outfitTrim, null)
            }
            // A headscarf moves with the head but drapes over the clothes.
            if (layers.scarf != 0) {
                Box(headMotion) { Layer(highRes, layers.scarf, null) }
            }
        }
    }
}

@Composable
private fun Layer(
    highRes: Boolean,
    resId: Int,
    tint: Color?,
    modifier: Modifier = Modifier
) {
    if (resId == 0) return
    val context = LocalContext.current
    val bitmap = remember(resId, highRes) { AvatarArt.bitmap(context, resId, highRes) }
    Image(
        bitmap = bitmap,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        colorFilter = tint?.let { ColorFilter.tint(it, BlendMode.Modulate) },
        modifier = modifier.fillMaxSize()
    )
}
