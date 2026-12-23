package com.example.ui.avatar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AvatarCatalog
import com.example.data.AvatarConfig
import com.example.data.AvatarPalettes

/** One tab of the editor: which styles it offers and how picking one changes the config. */
private data class StylePart(
    val label: String,
    val count: (AvatarCatalog) -> Int,
    val allowNone: Boolean,
    val get: (AvatarConfig) -> Int,
    val set: (AvatarConfig, Int) -> AvatarConfig
)

private data class ColorPart(
    val label: String,
    val palette: List<Long>,
    val get: (AvatarConfig) -> Int,
    val set: (AvatarConfig, Int) -> AvatarConfig
)

private val StyleParts = listOf(
    StylePart("Face", { it.heads }, false, { it.head }, { c, v -> c.copy(head = v) }),
    StylePart("Hair", { it.hairs }, true, { it.hair }, { c, v -> c.copy(hair = v) }),
    StylePart("Eyes", { it.eyes }, false, { it.eyes }, { c, v -> c.copy(eyes = v) }),
    StylePart("Brows", { it.brows }, false, { it.brows }, { c, v -> c.copy(brows = v) }),
    StylePart("Mouth", { it.mouths }, false, { it.mouth }, { c, v -> c.copy(mouth = v) }),
    StylePart("Beard", { it.facialHairs }, true, { it.facialHair }, { c, v -> c.copy(facialHair = v) }),
    StylePart("Outfit", { it.outfits }, false, { it.outfit }, { c, v -> c.copy(outfit = v) }),
    StylePart("Headwear", { it.headwears }, true, { it.headwear }, { c, v -> c.copy(headwear = v) }),
    StylePart("Extras", { it.accessories }, true, { it.accessory }, { c, v -> c.copy(accessory = v) })
)

private val ColorParts = listOf(
    ColorPart("Skin", AvatarPalettes.skin, { it.skinTone }, { c, v -> c.copy(skinTone = v) }),
    ColorPart("Hair colour", AvatarPalettes.hair, { it.hairColor }, { c, v -> c.copy(hairColor = v) }),
    ColorPart("Outfit colour", AvatarPalettes.outfit, { it.outfitColor }, { c, v -> c.copy(outfitColor = v) }),
    ColorPart("Background", AvatarPalettes.background, { it.background }, { c, v -> c.copy(background = v) })
)

/**
 * Full-screen avatar builder: a big live (animated) preview, a tab per part with
 * thumbnails of every style, colour swatches, randomize, save and cancel.
 */
@Composable
fun AvatarEditorScreen(
    initial: AvatarConfig?,
    onSave: (AvatarConfig) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    // The surface fills the screen; its content stays clear of the status and navigation bars.
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.safeDrawingPadding()) {
            AvatarEditorContent(
                initial = initial,
                onSave = onSave,
                onDismiss = onDismiss,
                // Leave room for the options on short screens.
                previewSize = if (maxHeight < 640.dp) 120.dp else 200.dp
            )
        }
    }
}

@Composable
fun AvatarEditorContent(
    initial: AvatarConfig?,
    onSave: (AvatarConfig) -> Unit,
    onDismiss: () -> Unit,
    previewSize: Dp = 200.dp
) {
    val context = LocalContext.current
    val catalog = remember { AvatarArt.catalog(context) }

    if (!catalog.isInstalled) {
        ArtMissing(onDismiss)
        return
    }

    var encoded by rememberSaveable { mutableStateOf((initial?.fitTo(catalog) ?: AvatarConfig.random(catalog)).encode()) }
    val config = AvatarConfig.decode(encoded) ?: AvatarConfig()
    fun update(c: AvatarConfig) { encoded = c.encode() }

    var celebrate by remember { mutableIntStateOf(0) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val parts = remember(catalog) { StyleParts.filter { it.count(catalog) > 0 } }
    val tabs = parts.map { it.label } + "Colours"

    Column(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Cancel") }
            Text(
                "Customize avatar",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { update(AvatarConfig.random(catalog)); celebrate++ },
                modifier = Modifier.testTag("avatar_randomize")
            ) { Icon(Icons.Filled.Casino, contentDescription = "Randomize") }
        }

        Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            LayeredAvatar(
                config = config,
                modifier = Modifier.size(previewSize),
                celebrateKey = celebrate,
                contentDescription = "Avatar preview"
            )
        }
        Text(
            "Tap your avatar to see it celebrate",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs.size) { i ->
                FilterChip(
                    selected = tab == i,
                    onClick = { tab = i },
                    label = { Text(tabs[i]) }
                )
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            val part = parts.getOrNull(tab)
            if (part != null) {
                StyleGrid(part, catalog, config) { update(it) }
            } else {
                ColorPanel(config) { update(it) }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(50.dp)) { Text("Cancel") }
            Button(
                onClick = { onSave(config) },
                modifier = Modifier.weight(1f).height(50.dp).testTag("avatar_save")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Save")
            }
        }
    }
}

@Composable
private fun StyleGrid(
    part: StylePart,
    catalog: AvatarCatalog,
    config: AvatarConfig,
    onChange: (AvatarConfig) -> Unit
) {
    val options = (if (part.allowNone) 0 else 1)..part.count(catalog)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(84.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(options.toList(), key = { it }) { style ->
            val selected = part.get(config) == style
            val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            Box(
                modifier = Modifier
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .border(if (selected) 3.dp else 1.dp, borderColor, RoundedCornerShape(20.dp))
                    .clickable { onChange(part.set(config, style)) }
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                if (style == 0) {
                    Icon(
                        Icons.Filled.Block,
                        contentDescription = "No ${part.label.lowercase()}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    // Thumbnails show the whole avatar wearing this option, without motion.
                    LayeredAvatar(
                        config = part.set(config, style),
                        modifier = Modifier.fillMaxSize(),
                        highRes = false,
                        animated = false,
                        contentDescription = "${part.label} $style"
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorPanel(config: AvatarConfig, onChange: (AvatarConfig) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(1),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        items(ColorParts, key = { it.label }) { part ->
            Column {
                Text(part.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(part.palette.size) { i ->
                        val selected = part.get(config) == i
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(part.palette[i]))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .clickable { onChange(part.set(config, i)) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = "${part.label} ${i + 1} selected",
                                    tint = if (Color(part.palette[i]).isLight()) Color.Black else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Color.isLight(): Boolean = (0.299f * red + 0.587f * green + 0.114f * blue) > 0.6f

@Composable
private fun ArtMissing(onDismiss: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("New avatars are on the way", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Custom animated avatars arrive in an upcoming update. Until then, pick one of the classic avatars.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onDismiss) { Text("OK") }
    }
}
