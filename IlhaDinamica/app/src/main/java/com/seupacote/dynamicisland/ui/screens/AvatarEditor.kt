package com.seupacote.dynamicisland.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seupacote.dynamicisland.characters.AVATAR_ID
import com.seupacote.dynamicisland.characters.AvatarFocus
import com.seupacote.dynamicisland.characters.AvatarThumb
import com.seupacote.dynamicisland.characters.CharacterAvatar
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.AvatarConfig
import com.seupacote.dynamicisland.data.AvatarMove
import com.seupacote.dynamicisland.data.AvatarPalettes
import com.seupacote.dynamicisland.data.AvatarPresets
import com.seupacote.dynamicisland.data.BeardStyle
import com.seupacote.dynamicisland.data.BodyType
import com.seupacote.dynamicisland.data.BottomStyle
import com.seupacote.dynamicisland.data.BrowStyle
import com.seupacote.dynamicisland.data.EarringStyle
import com.seupacote.dynamicisland.data.EyeShape
import com.seupacote.dynamicisland.data.FaceShape
import com.seupacote.dynamicisland.data.GlassesStyle
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.HairStyle
import com.seupacote.dynamicisland.data.HeadwearStyle
import com.seupacote.dynamicisland.data.IslandSettings
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.data.TopStyle
import kotlinx.coroutines.delay

private enum class EditorTab(val label: String) {
    BODY("Corpo"), SKIN("Pele"), FACE("Rosto"), EYES("Olhos"), HAIR("Cabelo"), BEARD("Barba"),
    TOP("Roupa"), BOTTOM("Calça/Saia"), SHOES("Sapatos"), GLASSES("Óculos"), EXTRAS("Acessórios"), MOVE("Animação"),
}

/** Atualiza o avatar e o deixa como personagem ativo. */
private fun setAvatar(transform: (AvatarConfig) -> AvatarConfig) {
    Graph.settings.update { it.copy(avatar = transform(it.avatar), characterId = AVATAR_ID) }
}

/** Editor do avatar 3D, no estilo dos editores de avatar das redes sociais. */
@Composable
fun AvatarEditorCard(s: IslandSettings) {
    val cfg = s.avatar
    var tab by rememberSaveable { mutableStateOf(EditorTab.BODY) }
    var tick by remember { mutableIntStateOf(0) }
    var kind by remember { mutableStateOf(AnimKind.SIGNATURE) }
    var name by remember { mutableStateOf(s.avatarName) }
    LaunchedEffect(name) {
        delay(600)
        if (name != s.avatarName) Graph.settings.update { it.copy(avatarName = name) }
    }
    fun play(k: AnimKind = AnimKind.SIGNATURE) { kind = k; tick++ }

    SectionCard("Meu avatar 3D") {
        // Prévia grande
        Box(
            Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF8EC5FC), Color(0xFFE0C3FC))))
                .clickable { play() },
            contentAlignment = Alignment.BottomCenter
        ) {
            CharacterAvatar(
                settings = s, size = 230.dp, reactionTick = tick, kind = kind,
                characterIdOverride = AVATAR_ID, avatarOverride = cfg,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = { play() }) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Animação")
            }
            OutlinedButton(onClick = { setAvatar { AvatarPresets.random(it.body).copy(move = it.move) }; play(AnimKind.SURPRISED) }) {
                Icon(Icons.Rounded.Casino, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Aleatório")
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = false, onClick = { play(AnimKind.GROUP) }, label = { Text("Grupo") })
            FilterChip(selected = false, onClick = { play(AnimKind.SURPRISED) }, label = { Text("Surpreso") })
            FilterChip(selected = false, onClick = { play(AnimKind.ANGRY) }, label = { Text("Bravo") })
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text("Nome do avatar") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        // Abas de categorias
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EditorTab.entries.forEach { t ->
                FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(t.label) })
            }
        }
        Spacer(Modifier.height(12.dp))

        when (tab) {
            EditorTab.BODY -> {
                Label("Tipo de corpo")
                OptionGrid(BodyType.entries, cfg.body, { it.label }, AvatarFocus.FULL, {
                    if (it == BodyType.MALE) AvatarPresets.male().copy(skin = cfg.skin, hairColor = cfg.hairColor, move = cfg.move)
                    else AvatarPresets.female().copy(skin = cfg.skin, hairColor = cfg.hairColor, move = cfg.move)
                }) { b -> setAvatar { cur ->
                    if (cur.body == b) cur
                    else if (b == BodyType.MALE) AvatarPresets.male().copy(skin = cur.skin, hairColor = cur.hairColor, eyeColor = cur.eyeColor, move = cur.move)
                    else AvatarPresets.female().copy(skin = cur.skin, hairColor = cur.hairColor, eyeColor = cur.eyeColor, move = cur.move)
                } }
                Text(
                    "Trocar o corpo aplica um visual inicial; depois você pode misturar qualquer cabelo, barba ou roupa.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            EditorTab.SKIN -> {
                Label("Tom de pele")
                Swatches(AvatarPalettes.skin, cfg.skin) { i -> setAvatar { it.copy(skin = i) } }
                SettingSwitch("Sardas", null, cfg.freckles) { v -> setAvatar { it.copy(freckles = v) } }
            }
            EditorTab.FACE -> {
                Label("Formato do rosto")
                OptionGrid(FaceShape.entries, cfg.face, { it.label }, AvatarFocus.HEAD, { cfg.copy(face = it) }) { v -> setAvatar { it.copy(face = v) } }
                Label("Sobrancelhas")
                OptionGrid(BrowStyle.entries, cfg.brows, { it.label }, AvatarFocus.HEAD, { cfg.copy(brows = it) }) { v -> setAvatar { it.copy(brows = v) } }
                Label("Boca / batom")
                Swatches(AvatarPalettes.lips, cfg.lipColor, firstIsNone = true) { i -> setAvatar { it.copy(lipColor = i) } }
            }
            EditorTab.EYES -> {
                Label("Formato dos olhos")
                OptionGrid(EyeShape.entries, cfg.eyes, { it.label }, AvatarFocus.HEAD, { cfg.copy(eyes = it) }) { v -> setAvatar { it.copy(eyes = v) } }
                Label("Cor dos olhos")
                Swatches(AvatarPalettes.eyes, cfg.eyeColor) { i -> setAvatar { it.copy(eyeColor = i) } }
            }
            EditorTab.HAIR -> {
                Label("Corte")
                OptionGrid(HairStyle.entries, cfg.hair, { it.label }, AvatarFocus.HEAD, { cfg.copy(hair = it, headwear = com.seupacote.dynamicisland.data.HeadwearStyle.NONE) }) { v -> setAvatar { it.copy(hair = v) } }
                Label("Cor do cabelo (e da barba)")
                Swatches(AvatarPalettes.hair, cfg.hairColor) { i -> setAvatar { it.copy(hairColor = i) } }
            }
            EditorTab.BEARD -> {
                Label("Barba")
                OptionGrid(BeardStyle.entries, cfg.beard, { it.label }, AvatarFocus.HEAD, { cfg.copy(beard = it) }) { v -> setAvatar { it.copy(beard = v) } }
                Label("Cor (a mesma do cabelo)")
                Swatches(AvatarPalettes.hair, cfg.hairColor) { i -> setAvatar { it.copy(hairColor = i) } }
            }
            EditorTab.TOP -> {
                Label("Parte de cima")
                OptionGrid(TopStyle.entries, cfg.top, { it.label }, AvatarFocus.FULL, { cfg.copy(top = it) }) { v -> setAvatar { it.copy(top = v) } }
                Label("Cor")
                Swatches(AvatarPalettes.clothes, cfg.topColor) { i -> setAvatar { it.copy(topColor = i) } }
            }
            EditorTab.BOTTOM -> {
                Label("Parte de baixo")
                OptionGrid(BottomStyle.entries, cfg.bottom, { it.label }, AvatarFocus.FULL, {
                    cfg.copy(bottom = it, top = if (cfg.top == TopStyle.DRESS) TopStyle.TSHIRT else cfg.top)
                }) { v -> setAvatar { it.copy(bottom = v, top = if (it.top == TopStyle.DRESS) TopStyle.TSHIRT else it.top) } }
                Label("Cor")
                Swatches(AvatarPalettes.clothes, cfg.bottomColor) { i -> setAvatar { it.copy(bottomColor = i) } }
            }
            EditorTab.SHOES -> {
                Label("Cor dos sapatos")
                Swatches(AvatarPalettes.clothes, cfg.shoeColor) { i -> setAvatar { it.copy(shoeColor = i) } }
            }
            EditorTab.GLASSES -> {
                Label("Óculos")
                OptionGrid(GlassesStyle.entries, cfg.glasses, { it.label }, AvatarFocus.HEAD, { cfg.copy(glasses = it) }) { v -> setAvatar { it.copy(glasses = v) } }
            }
            EditorTab.EXTRAS -> {
                Label("Na cabeça")
                OptionGrid(HeadwearStyle.entries, cfg.headwear, { it.label }, AvatarFocus.HEAD, { cfg.copy(headwear = it) }) { v -> setAvatar { it.copy(headwear = v) } }
                Label("Brincos")
                OptionGrid(EarringStyle.entries, cfg.earrings, { it.label }, AvatarFocus.HEAD, { cfg.copy(earrings = it) }) { v -> setAvatar { it.copy(earrings = v) } }
            }
            EditorTab.MOVE -> {
                Label("Quando chegar mensagem de um contato")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AvatarMove.entries.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { m ->
                                FilterChip(
                                    selected = cfg.move == m,
                                    onClick = {
                                        setAvatar { it.copy(move = m) }
                                        play()
                                        IslandStateManager.react(AnimKind.SIGNATURE)
                                    },
                                    label = { Text(m.label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Mensagens de grupo do WhatsApp têm animação própria: seus \"amigos\" aparecem dos lados e acenam. " +
                        "Às vezes o avatar também fica surpreso ou bravo com o que você faz.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
}

/** Grade de opções com miniaturas do próprio avatar. */
@Composable
private fun <T> OptionGrid(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    focus: AvatarFocus,
    preview: (T) -> AvatarConfig,
    onPick: (T) -> Unit,
) {
    val cell: Dp = 72.dp
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { opt ->
                    val isSel = opt == selected
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onPick(opt) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .size(cell)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(
                                    if (isSel) 2.dp else 0.dp,
                                    if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    RoundedCornerShape(16.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            AvatarThumb(preview(opt), cell, focus = focus)
                        }
                        Text(
                            label(opt), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Bolinhas de cor (índice na paleta). */
@Composable
private fun Swatches(colors: List<Long>, selected: Int, firstIsNone: Boolean = false, onPick: (Int) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        colors.forEachIndexed { i, c ->
            val color = if (firstIsNone && i == 0) MaterialTheme.colorScheme.surfaceContainerHigh else Color(c)
            val isSel = i == selected
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        if (isSel) 3.dp else 1.dp,
                        if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape
                    )
                    .clickable { onPick(i) },
                contentAlignment = Alignment.Center
            ) {
                when {
                    isSel -> Icon(Icons.Rounded.Check, null, tint = if (color.luminance() > 0.5f) Color.Black else Color.White, modifier = Modifier.size(18.dp))
                    firstIsNone && i == 0 -> Text("—", fontSize = 14.sp)
                }
            }
        }
    }
}
