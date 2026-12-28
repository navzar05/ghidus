package ro.ghidus.joc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import ro.ghidus.joc.game.Answer
import ro.ghidus.joc.game.Sensitivity
import ro.ghidus.joc.R
import ro.ghidus.joc.data.Difficulty
import ro.ghidus.joc.game.GameViewModel
import ro.ghidus.joc.game.Screen
import ro.ghidus.joc.game.Tilt
import ro.ghidus.joc.game.pluralOf
import ro.ghidus.joc.game.Plural

@Composable
fun GhidusApp(vm: GameViewModel) = GhidusTheme {
    BackHandler(vm.screen != Screen.HOME) { vm.back() }
    Surface(Modifier.fillMaxSize(), color = Plum) {
        when (vm.screen) {
            Screen.HOME -> Home(vm)
            Screen.HELP -> Help(vm)
            Screen.SETTINGS -> Settings(vm)
            Screen.CUSTOM -> CustomWords(vm)
            Screen.SETUP -> Setup(vm)
            Screen.READY -> Ready(vm)
            Screen.ROUND -> Round(vm)
            Screen.RESULT -> Result(vm)
            Screen.FINAL -> Final(vm)
        }
    }
    if (vm.confirmQuit) AlertDialog(
        onDismissRequest = vm::dismissQuit,
        title = { Text(stringResource(R.string.quit_title)) },
        text = { Text(stringResource(R.string.quit_text)) },
        confirmButton = { TextButton(vm::goHome) { Text(stringResource(R.string.quit)) } },
        dismissButton = { TextButton(vm::dismissQuit) { Text(stringResource(R.string.stay)) } },
    )
}

// ---------- Shared pieces ----------

@Composable
private fun points(n: Int) = stringResource(
    when (pluralOf(n)) {
        Plural.ONE -> R.string.points_one
        Plural.FEW -> R.string.points_few
        Plural.MANY -> R.string.points_many
    },
    n,
)

@Composable
private fun Title(text: String, modifier: Modifier = Modifier, size: Int = 32, align: TextAlign = TextAlign.Start) = Text(
    text, modifier, color = Cream, fontSize = size.sp, lineHeight = (size * 1.15).sp, fontWeight = FontWeight.Black,
    textAlign = align,
)

@Composable
private fun BigButton(text: String, modifier: Modifier = Modifier, color: Color = Coral, enabled: Boolean = true, onClick: () -> Unit) = Button(
    onClick, modifier.heightIn(min = 60.dp), enabled, shape = RoundedCornerShape(14.dp),
    colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Plum, disabledContainerColor = PlumLight, disabledContentColor = Muted),
) { Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }

/** Portrait page: scrolling content with an optional pinned action. */
@Composable
private fun Page(
    title: String, onBack: () -> Unit, action: @Composable (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) = Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
    TextButton(onBack, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.back), color = Mustard, fontSize = 16.sp) }
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Title(title)
        content()
    }
    if (action != null) Box(Modifier.padding(vertical = 12.dp)) { action() }
}

// ---------- Screens ----------

@Composable
private fun Home(vm: GameViewModel) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    // Room for the emblem and three lines of text, whatever text size the phone uses.
    val cardHeight = 118.dp + with(LocalDensity.current) { (20.sp.toDp() * 1.08f) * 3 } + 4.dp
    LazyVerticalGrid(
        GridCells.Adaptive(130.dp),
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp,
            top = insets.calculateTopPadding() + 16.dp, bottom = insets.calculateBottomPadding() + 20.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                StitchBand(Coral, Mustard)
                Title(stringResource(R.string.app_name), Modifier.padding(top = 16.dp), size = 52)
                Text(stringResource(R.string.tagline), color = Muted, fontSize = 17.sp)
                Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    listOf(R.string.how_to to Screen.HELP, R.string.settings to Screen.SETTINGS).forEach { (label, target) ->
                        TextButton({ vm.open(target) }, contentPadding = PaddingValues(0.dp)) {
                            Text(stringResource(label), color = Mustard, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Banner("mix", Mustard, stringResource(R.string.mix), stringResource(R.string.mix_hint)) { vm.chooseDeck(null) }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            val count = vm.customWords.size
            Banner(
                "proprii", Coral, stringResource(R.string.custom),
                if (count == 0) stringResource(R.string.custom_hint) else stringResource(R.string.custom_count, count),
            ) { vm.open(Screen.CUSTOM) }
        }
        itemsIndexed(vm.decks, key = { _, d -> d.id }) { i, deck ->
            Column(
                Modifier.fillMaxWidth().height(cardHeight).clip(RoundedCornerShape(14.dp))
                    .background(deckColors[(i + i / 4 * 2) % deckColors.size])
                    .clickable(role = Role.Button) { vm.chooseDeck(deck) }.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DeckEmblem(deck.id, Plum, Modifier.size(80.dp))
                FittedText(deck.name, Modifier.weight(1f).fillMaxWidth(), Alignment.BottomStart, TextAlign.Start, largest = with(LocalDensity.current) { 20.sp.toDp() }, smallest = 11.dp, step = 1)
            }
        }
    }
}

@Composable
private fun Banner(emblem: String, color: Color, title: String, hint: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(PlumLight)
        .clickable(role = Role.Button, onClick = onClick).padding(16.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
) {
    DeckEmblem(emblem, color, Modifier.size(76.dp))
    Column {
        Text(title, color = Cream, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Text(hint, color = Muted, fontSize = 16.sp)
    }
}

@Composable
private fun CustomWords(vm: GameViewModel) {
    var typed by rememberSaveable { mutableStateOf("") }
    val missing = GameViewModel.MIN_CUSTOM - vm.customWords.size
    Page(stringResource(R.string.custom), vm::back, action = {
        BigButton(
            if (missing > 0) stringResource(R.string.custom_missing, GameViewModel.MIN_CUSTOM) else stringResource(R.string.custom_play),
            Modifier.fillMaxWidth(), enabled = missing <= 0,
        ) { vm.chooseDeck(vm.customDeck) }
    }) {
        Text(stringResource(R.string.custom_help), color = Muted, fontSize = 16.sp, lineHeight = 23.sp)
        OutlinedTextField(
            typed, { typed = it }, Modifier.fillMaxWidth(), minLines = 2, maxLines = 6,
            label = { Text(stringResource(R.string.custom_label)) }, shape = RoundedCornerShape(14.dp),
        )
        BigButton(stringResource(R.string.custom_add), Modifier.fillMaxWidth(), Mustard, enabled = typed.isNotBlank()) {
            vm.addCustomWords(typed)
            typed = ""
        }
        vm.customWords.asReversed().forEach { word ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PlumLight).padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(word, Modifier.weight(1f).padding(vertical = 12.dp), color = Cream, fontSize = 18.sp)
                val delete = stringResource(R.string.custom_delete_word, word)
                TextButton({ vm.removeCustomWord(word) }, Modifier.semantics { contentDescription = delete }) {
                    Text(stringResource(R.string.custom_delete), color = Coral)
                }
            }
        }
    }
}

@Composable
private fun Help(vm: GameViewModel) = Page(stringResource(R.string.how_to), vm::back) {
    listOf(
        R.string.help_1_title to R.string.help_1, R.string.help_2_title to R.string.help_2,
        R.string.help_3_title to R.string.help_3, R.string.help_4_title to R.string.help_4,
        R.string.help_5_title to R.string.help_5,
    ).forEachIndexed { i, (title, body) ->
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("${i + 1}", color = deckColors[i % 4], fontSize = 34.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(28.dp))
            Column {
                Text(stringResource(title), color = Cream, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(body), color = Muted, fontSize = 16.sp, lineHeight = 23.sp)
            }
        }
    }
}

@Composable
private fun Settings(vm: GameViewModel) = Page(stringResource(R.string.settings), vm::back) {
    SwitchRow(stringResource(R.string.sound), null, vm.soundOn, true, vm::updateSound)
    SwitchRow(stringResource(R.string.vibration), null, vm.vibrationOn, true, vm::updateVibration)
    SwitchRow(
        stringResource(R.string.buttons),
        stringResource(if (vm.hasSensor) R.string.buttons_hint else R.string.no_sensor),
        vm.showButtons, vm.hasSensor, vm::updateButtons,
    )
    if (!vm.showButtons) Choice(stringResource(R.string.sensitivity), Sensitivity.entries, vm.sensitivity, vm::updateSensitivity) {
        stringResource(
            when (it) {
                Sensitivity.LOW -> R.string.sensitivity_low
                Sensitivity.MEDIUM -> R.string.sensitivity_medium
                Sensitivity.HIGH -> R.string.sensitivity_high
            },
        )
    }
    if (!vm.showButtons) Text(stringResource(R.string.sensitivity_hint), color = Muted, fontSize = 15.sp)
    if (vm.hiddenWords.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.hidden_count, vm.hiddenWords.size), Modifier.weight(1f), color = Cream, fontSize = 19.sp)
        TextButton(vm::showAllHidden) { Text(stringResource(R.string.hidden_reset), color = Mustard, fontSize = 16.sp) }
    }
    var askAge by remember { mutableStateOf(false) }
    SwitchRow(stringResource(R.string.adult), stringResource(R.string.adult_hint), vm.adultOn, true) {
        if (it) askAge = true else vm.updateAdult(false)
    }
    if (vm.adultOn) Text(stringResource(R.string.voice_credit), color = Muted, fontSize = 14.sp)
    if (askAge) AlertDialog(
        onDismissRequest = { askAge = false },
        title = { Text(stringResource(R.string.adult_title)) },
        text = { Text(stringResource(R.string.adult_text)) },
        confirmButton = {
            TextButton({ askAge = false; vm.updateAdult(true) }) { Text(stringResource(R.string.adult_yes)) }
        },
        dismissButton = { TextButton({ askAge = false }) { Text(stringResource(R.string.back)) } },
    )
}

@Composable
private fun SwitchRow(label: String, hint: String?, on: Boolean, enabled: Boolean, set: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, enabled, Role.Switch, onValueChange = set).padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).padding(end = 16.dp)) {
        Text(label, color = Cream, fontSize = 19.sp)
        if (hint != null) Text(hint, color = Muted, fontSize = 15.sp)
    }
    Switch(on, null, enabled = enabled)
}

@Composable
private fun Setup(vm: GameViewModel) {
    val context = androidx.compose.ui.platform.LocalResources.current
    Page(vm.deck?.name ?: stringResource(R.string.mix), vm::back, action = {
        BigButton(stringResource(R.string.start), Modifier.fillMaxWidth()) {
            vm.startMatch { context.getString(R.string.team_default, it) }
        }
    }) {
        if (vm.deck == null) MixPicker(vm)
        if (vm.deck?.custom != true) Choice(stringResource(R.string.difficulty), Difficulty.entries, vm.difficulty, vm::updateDifficulty) {
            stringResource(
                when (it) {
                    Difficulty.EASY -> R.string.easy
                    Difficulty.HARD -> R.string.hard
                    Difficulty.ALL -> R.string.all_levels
                },
            )
        }
        Choice(stringResource(R.string.mode), listOf(true, false), vm.teamsOn, vm::updateTeamsOn) {
            stringResource(if (it) R.string.with_teams else R.string.without_teams)
        }
        if (vm.teamsOn) TeamSetup(vm)
        Choice(stringResource(R.string.duration), listOf(60, 90, 120), vm.seconds, vm::updateSeconds) {
            stringResource(R.string.seconds_short, it)
        }
    }
}

@Composable
private fun TeamSetup(vm: GameViewModel) = Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Stepper(stringResource(R.string.teams), vm.teamCount, 2..GameViewModel.MAX_TEAMS, vm::updateTeamCount)
    repeat(vm.teamCount) { i ->
        OutlinedTextField(
            vm.teamNames[i], { vm.updateTeamName(i, it) }, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text(stringResource(R.string.team_default, i + 1), color = Muted) },
            shape = RoundedCornerShape(14.dp),
        )
    }
    Stepper(stringResource(R.string.rounds), vm.rounds, 1..5, vm::updateRounds)
}

@Composable
private fun <T> Choice(label: String, options: List<T>, value: T, set: (T) -> Unit, name: @Composable (T) -> String) =
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, color = Cream, fontSize = 18.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            options.forEach { option ->
                val chosen = option == value
                Box(
                    Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (chosen) Mustard else PlumLight)
                        .selectable(chosen, role = Role.RadioButton) { set(option) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(name(option), color = if (chosen) Plum else Cream, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

@Composable
private fun MixPicker(vm: GameViewModel) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(stringResource(R.string.mix_pick), color = Cream, fontSize = 18.sp)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        vm.mixDecks.forEach { d ->
            val on = d.id in vm.mixIds
            Text(
                d.name,
                Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) Mint else PlumLight)
                    .toggleable(on, role = Role.Checkbox) { vm.toggleMix(d.id) }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                color = if (on) Plum else Muted, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun Stepper(label: String, value: Int, range: IntRange, set: (Int) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f), color = Cream, fontSize = 18.sp)
    val less = stringResource(R.string.less, label)
    val more = stringResource(R.string.more, label)
    FilledTonalButton({ set(value - 1) }, Modifier.size(52.dp).semantics { contentDescription = less }, value > range.first,
        shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(0.dp)) { Text("−", fontSize = 24.sp) }
    Text("$value", Modifier.width(48.dp), color = Cream, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    FilledTonalButton({ set(value + 1) }, Modifier.size(52.dp).semantics { contentDescription = more }, value < range.last,
        shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(0.dp)) { Text("+", fontSize = 24.sp) }
}

@Composable
private fun Ready(vm: GameViewModel) {
    val engine = vm.engine ?: return
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (vm.teamsOn) {
                engine.teamName + "  ·  " + stringResource(R.string.round_of, engine.round, engine.config.roundsPerTeam)
            } else {
                vm.deck?.name ?: stringResource(R.string.mix)
            },
            color = Mustard, fontSize = 20.sp, fontWeight = FontWeight.Bold,
        )
        Column(Modifier.weight(1f), Arrangement.Center, Alignment.CenterHorizontally) {
            val count = vm.countdown
            if (count != null) {
                Text("$count", color = Coral, fontSize = 150.sp, fontWeight = FontWeight.Black)
            } else {
                Title(stringResource(R.string.to_forehead), size = 40, align = TextAlign.Center)
                Text(stringResource(R.string.to_forehead_hint), color = Muted, fontSize = 20.sp)
                if (vm.secondsLeft < engine.config.seconds) {
                    Text(stringResource(R.string.time_left, vm.secondsLeft), color = Cream, fontSize = 18.sp)
                }
                if (vm.showButtons) BigButton(stringResource(R.string.start_round), Modifier.padding(top = 20.dp), onClick = vm::startCountdown)
            }
        }
        StitchBand(Coral, Mustard)
    }
}

@Composable
private fun Round(vm: GameViewModel) {
    val feedback = vm.feedback
    val background = when (feedback) { Tilt.CORRECT -> Mint; Tilt.PASS -> Mustard; null -> if (vm.isAdultWord) HotPink else Cream }
    Column(Modifier.fillMaxSize().background(background).safeDrawingPadding().padding(horizontal = 24.dp, vertical = 14.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text("${vm.secondsLeft}", color = if (vm.secondsLeft <= 5) Color(0xFFB3261E) else Plum, fontSize = 34.sp, fontWeight = FontWeight.Black)
            Text(
                vm.answers.count { it.guessed }.let { points(it) },
                color = Plum, fontSize = 24.sp, fontWeight = FontWeight.Bold,
            )
        }
        FittedWord(
            when (feedback) {
                Tilt.CORRECT -> stringResource(R.string.correct)
                Tilt.PASS -> stringResource(R.string.pass)
                null -> vm.word
            },
            Modifier.weight(1f).fillMaxWidth(),
        )
        if (vm.showButtons) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BigButton(stringResource(R.string.pass), Modifier.weight(1f), Mustard) { vm.answer(Tilt.PASS) }
            BigButton(stringResource(R.string.correct_button), Modifier.weight(1f), Mint) { vm.answer(Tilt.CORRECT) }
        } else StitchBand(Plum, Coral)
    }
}

/** Shows text as large as it fits, wrapping only between words. */
@Composable
private fun FittedWord(text: String, modifier: Modifier) =
    FittedText(text, modifier, Alignment.Center, TextAlign.Center, largest = 150.dp, smallest = 24.dp, step = 6)

@Composable
private fun FittedText(
    text: String, modifier: Modifier, place: Alignment, align: TextAlign, largest: Dp, smallest: Dp, step: Int,
) = BoxWithConstraints(modifier, place) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val style = remember(text, width, height, density, largest) {
        fun at(px: Int) = with(density) {
            TextStyle(color = Plum, fontSize = px.toSp(), lineHeight = (px * 1.08f).toSp(), fontWeight = FontWeight.Black, textAlign = align)
        }
        fun fits(px: Int): Boolean {
            val style = at(px)
            return text.split(' ').all { measurer.measure(it, style, softWrap = false).size.width <= width } &&
                measurer.measure(text, style, constraints = Constraints(maxWidth = width)).size.height <= height
        }
        val top = with(density) { largest.roundToPx() }
        val bottom = with(density) { smallest.roundToPx() }
        at((top downTo bottom step step).firstOrNull(::fits) ?: bottom)
    }
    Text(text, style = style)
}

@Composable
private fun Result(vm: GameViewModel) {
    val engine = vm.engine ?: return
    val score = vm.answers.count { it.guessed }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
        Title(stringResource(R.string.time_up), Modifier.padding(top = 20.dp))
        val total = points(score)
        Text(if (vm.teamsOn) engine.teamName + ": " + total else total, color = Mustard, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            stringResource(if (vm.answers.isEmpty()) R.string.no_words else R.string.fix_hint),
            Modifier.padding(vertical = 10.dp), color = Muted, fontSize = 16.sp,
        )
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(vm.answers) { i, a -> AnswerRow(vm, i, a) }
        }
        if (!vm.teamsOn) AgainOrHome(vm, stringResource(R.string.another_round)) else BigButton(
            if (engine.isLastTurn) stringResource(R.string.see_final) else stringResource(R.string.next_team, engine.nextTeamName),
            Modifier.fillMaxWidth().padding(vertical = 12.dp), onClick = vm::finishTurn,
        )
    }
}

@Composable
private fun Final(vm: GameViewModel) {
    val engine = vm.engine ?: return
    val standings = engine.standings()
    val winners = standings.filter { it.place == 1 }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
        StitchBand(Coral, Mustard, Modifier.padding(top = 16.dp))
        Text(stringResource(R.string.final_title), Modifier.padding(top = 16.dp), color = Mustard, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Title(
            if (winners.size == 1) stringResource(R.string.winner, winners[0].team) else stringResource(R.string.tie),
            Modifier.padding(bottom = 16.dp), size = 36,
        )
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(standings) { _, s ->
                val first = s.place == 1
                val ink = if (first) Plum else Cream
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (first) Mustard else PlumLight).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${s.place}", Modifier.width(36.dp), color = ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Text(s.team, Modifier.weight(1f), color = ink, fontSize = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(points(s.score), color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        AgainOrHome(vm, stringResource(R.string.again))
    }
}

/** Tap to correct the result, press and hold to never see the word again. */
@Composable
private fun AnswerRow(vm: GameViewModel, index: Int, answer: Answer) {
    val hidden = answer.word in vm.hiddenWords
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PlumLight)
            .combinedClickable(
                role = Role.Checkbox,
                onLongClickLabel = stringResource(if (hidden) R.string.unhide else R.string.hide),
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.toggleHidden(answer.word)
                },
            ) { vm.toggleAnswer(index) }
            .semantics { toggleableState = ToggleableState(answer.guessed) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                answer.word, color = if (answer.guessed) Cream else Muted, fontSize = 19.sp,
                textDecoration = if (answer.guessed) null else TextDecoration.LineThrough,
            )
            if (hidden) Text(stringResource(R.string.hidden_note), color = Coral, fontSize = 14.sp)
        }
        Text(
            stringResource(if (answer.guessed) R.string.correct_button else R.string.pass),
            color = if (answer.guessed) Mint else Mustard, fontSize = 16.sp, fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun AgainOrHome(vm: GameViewModel, again: String) = Column(Modifier.padding(vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
    BigButton(again, Modifier.fillMaxWidth(), onClick = vm::playAgain)
    TextButton(vm::goHome, Modifier.fillMaxWidth()) { Text(stringResource(R.string.home), color = Mustard, fontSize = 18.sp) }
}
