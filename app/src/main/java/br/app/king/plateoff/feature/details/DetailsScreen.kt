package br.app.king.plateoff.feature.details

import android.app.Application
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import br.app.king.plateoff.core.listing.BrazilLocations
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AirportShuttle
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.app.king.plateoff.R
import br.app.king.plateoff.core.listing.ListingFormat
import br.app.king.plateoff.core.listing.VehicleInput
import br.app.king.plateoff.core.listing.VehicleType
import br.app.king.plateoff.core.template.TemplateResources
import br.app.king.plateoff.ui.theme.adCarChipColors

private val DetailsStep.shortRes get() = when (this) {
    DetailsStep.TYPE -> R.string.step_type_short
    DetailsStep.MODEL -> R.string.step_model_short
    DetailsStep.USAGE -> R.string.step_usage_short
    DetailsStep.PRICE -> R.string.step_price_short
    DetailsStep.HIGHLIGHTS -> R.string.step_highlights_short
    DetailsStep.CONTACT -> R.string.step_contact_short
}
private val DetailsStep.titleRes get() = when (this) {
    DetailsStep.TYPE -> R.string.step_type_title
    DetailsStep.MODEL -> R.string.step_model_title
    DetailsStep.USAGE -> R.string.step_usage_title
    DetailsStep.PRICE -> R.string.step_price_title
    DetailsStep.HIGHLIGHTS -> R.string.step_highlights_title
    DetailsStep.CONTACT -> R.string.step_contact_title
}
private val DetailsStep.whyRes get() = when (this) {
    DetailsStep.TYPE -> R.string.step_type_why
    DetailsStep.MODEL -> R.string.step_model_why
    DetailsStep.USAGE -> R.string.step_usage_why
    DetailsStep.PRICE -> R.string.step_price_why
    DetailsStep.HIGHLIGHTS -> R.string.step_highlights_why
    DetailsStep.CONTACT -> R.string.step_contact_why
}

/**
 * Cadastro do veículo em passos curtos: um assunto por tela, com o motivo de cada informação e a prévia de como ela
 * aparece no anúncio. Salvamento automático (ViewModel); voltar do sistema volta um passo.
 */
@Composable
fun DetailsScreen(onBack: () -> Unit, onContinue: (() -> Unit)?) {
    val context = LocalContext.current
    val vm: DetailsViewModel = viewModel { DetailsViewModel(context.applicationContext as Application, createSavedStateHandle()) }
    val form by vm.form.collectAsStateWithLifecycle()
    val step by vm.step.collectAsStateWithLifecycle()
    val steps = DetailsStep.entries
    // Erro do preço só depois de tentar avançar (antes, "Obrigatório" é apenas indicação).
    var priceAttempted by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = step.ordinal > 0) { vm.goTo(steps[step.ordinal - 1]) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        // Topo compacto: o passo atual já diz onde o usuário está (o título da etapa vem logo abaixo, no conteúdo).
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
            Text(
                stringResource(R.string.step_counter, step.ordinal + 1, DetailsStep.entries.size) + " · " + stringResource(step.shortRes),
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
        }
        val f = form
        if (f == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        StepProgress(step, f, onSelect = vm::goTo)

        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                (slideInHorizontally(tween(260)) { it / 6 * dir } + fadeIn(tween(260))) togetherWith
                    (slideOutHorizontally(tween(170)) { -it / 6 * dir } + fadeOut(tween(170)))
            },
            label = "details-step",
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { s ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StepHeader(s)
                val advance = { if (s.canAdvance(f) && !s.isLast) vm.goTo(steps[s.ordinal + 1]) }
                when (s) {
                    DetailsStep.TYPE -> TypeCards(f.type) { t -> vm.update { it.copy(type = t) }; vm.goTo(DetailsStep.MODEL) }
                    DetailsStep.MODEL -> ModelStep(f, vm, advance)
                    DetailsStep.USAGE -> UsageStep(f, vm, advance)
                    DetailsStep.PRICE -> PriceField(f, vm, showError = priceAttempted, onDone = { priceAttempted = true; advance() })
                    DetailsStep.HIGHLIGHTS -> Highlights(f, vm)
                    DetailsStep.CONTACT -> ContactStep(f, vm)
                }
                WhyCard(stringResource(s.whyRes))
                AdPreview(f)
                Spacer(Modifier.height(8.dp))
            }
        }

        // Ações fixas embaixo: voltar + avançar ("Pular" quando o passo opcional está vazio).
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (step.ordinal > 0) {
                OutlinedButton(onClick = { vm.goTo(steps[step.ordinal - 1]) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.step_back), maxLines = 1)
                }
            }
            val label = when {
                step.isLast -> R.string.step_finish
                !step.required && !step.filled(f) -> R.string.step_skip
                else -> R.string.step_next
            }
            Button(
                onClick = {
                    if (step == DetailsStep.PRICE) priceAttempted = true
                    when {
                        !step.canAdvance(f) -> Unit
                        step.isLast -> onContinue?.invoke()
                        else -> vm.goTo(steps[step.ordinal + 1])
                    }
                },
                // Preço vazio: o botão continua ativo para mostrar o erro junto do campo (em vez de um botão "morto").
                enabled = step.canAdvance(f) || step == DetailsStep.PRICE,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text(stringResource(label), maxLines = 2, textAlign = TextAlign.Center) }
        }
    }
}

/** Progresso segmentado; cada segmento leva direto ao passo (alvo de toque de 48 dp). */
@Composable
private fun StepProgress(current: DetailsStep, f: DetailsForm, onSelect: (DetailsStep) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DetailsStep.entries.forEach { s ->
                val active = s == current
                val done = s.ordinal < current.ordinal || (s != current && s.filled(f) && s != DetailsStep.TYPE)
                // Concluído e atual em cobalto (contraste ≥ 3:1 com o fundo); o atual é mais alto. Pendente: contorno.
                val color = if (active || done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                val name = stringResource(R.string.step_go_to, s.ordinal + 1, stringResource(s.shortRes))
                Box(
                    Modifier.weight(1f).height(48.dp)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(s) })
                        .semantics { contentDescription = name },
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.fillMaxWidth().height(if (active) 8.dp else 4.dp).clip(RoundedCornerShape(4.dp)).background(color)) }
            }
        }
    }
}

@Composable
private fun StepHeader(s: DetailsStep) {
    Column {
        Text(
            stringResource(if (s.required) R.string.step_required else R.string.step_optional).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = if (s.required) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(s.titleRes), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 2.dp).semantics { heading() },
        )
    }
}

/** "Por que isso importa": menta como destaque pontual (Brand Kit), texto grafite. */
@Composable
private fun WhyCard(text: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp)) {
            Icon(Icons.Outlined.LightMode, null, Modifier.size(20.dp))
            Column(Modifier.padding(start = 10.dp)) {
                Text(stringResource(R.string.step_why), style = MaterialTheme.typography.labelLarge)
                Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/** Prévia ao vivo: o que cada passo já colocou no anúncio (título, preço, dados, destaques). */
@Composable
private fun AdPreview(f: DetailsForm) {
    val v = f.toVehicle()
    val title = v.title.ifBlank { stringResource(TemplateResources.typeNameRes(v.type)) }
    val facts = listOfNotNull(
        v.year?.toString(),
        v.mileage?.let { ListingFormat.number(it.toLong()) + " " + v.mileageUnit },
        v.location.ifBlank { null },
    ).joinToString(" · ")
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(stringResource(R.string.step_preview), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            v.price?.let {
                Text(ListingFormat.price(it, v.currency), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
            if (facts.isNotEmpty()) Text(facts, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            v.highlights.take(3).forEach { h ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Icon(Icons.Outlined.CheckCircle, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(h, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

/** Tipo de veículo em cartões grandes (2 por linha); escolher já avança. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeCards(selected: VehicleType, onSelect: (VehicleType) -> Unit) {
    val options: List<Triple<VehicleType, ImageVector, Int>> = listOf(
        Triple(VehicleType.CAR, Icons.Outlined.DirectionsCar, R.string.type_car),
        Triple(VehicleType.MOTORCYCLE, Icons.Outlined.TwoWheeler, R.string.type_motorcycle),
        Triple(VehicleType.TRUCK, Icons.Outlined.LocalShipping, R.string.type_truck),
        Triple(VehicleType.VAN, Icons.Outlined.AirportShuttle, R.string.type_van),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = 2) {
        options.forEach { (type, icon, label) ->
            val isSel = selected == type
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    contentColor = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                ),
                border = BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.weight(1f).heightIn(min = 104.dp)
                    .clip(MaterialTheme.shapes.large)
                    .selectable(selected = isSel, role = Role.RadioButton, onClick = { onSelect(type) }),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Icon(icon, null, Modifier.size(32.dp), tint = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(label), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun ModelStep(f: DetailsForm, vm: DetailsViewModel, advance: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (f.make.isBlank()) runCatching { first.requestFocus() } }
    TextInput(stringResource(R.string.field_make), f.make, KeyboardCapitalization.Words, Modifier.focusRequester(first)) { v -> vm.update { it.copy(make = v) } }
    TextInput(stringResource(R.string.field_model), f.model, KeyboardCapitalization.Words) { v -> vm.update { it.copy(model = v) } }
    TextInput(stringResource(R.string.field_version), f.version, KeyboardCapitalization.Words, imeAction = ImeAction.Done, onDone = advance) { v -> vm.update { it.copy(version = v) } }
}

@Composable
private fun UsageStep(f: DetailsForm, vm: DetailsViewModel, advance: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (f.year.isBlank()) runCatching { first.requestFocus() } }
    OutlinedTextField(
        value = f.year,
        onValueChange = { v -> vm.update { it.copy(year = VehicleInput.yearDigits(v)) } },
        label = { Text(stringResource(R.string.field_year)) },
        isError = f.yearError,
        supportingText = if (f.yearError) {
            { Text(stringResource(R.string.year_invalid, VehicleInput.MIN_YEAR, VehicleInput.maxYear())) }
        } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().focusRequester(first),
    )
    GroupedNumberField(
        label = stringResource(R.string.field_mileage),
        digits = f.mileage,
        parse = VehicleInput::mileageDigits,
        suffix = f.mileageUnit,
        imeAction = ImeAction.Done,
        onDone = advance,
        onDigits = { d -> vm.update { it.copy(mileage = d) } },
    )
}

@Composable
private fun ContactStep(f: DetailsForm, vm: DetailsViewModel) {
    val brazil by vm.brazil.collectAsStateWithLifecycle()
    val country = LocalConfiguration.current.locales[0].country
    val br = brazil
    // Brasil: estado → cidade da lista oficial (offline). Fora dele, cidade livre.
    if (br != null && (f.currency == "BRL" || country == "BR" || f.state.isNotBlank())) {
        StatePicker(br, f.state, onSelect = vm::setState)
        CityPicker(br, f.state, f.city) { v -> vm.update { it.copy(city = v) } }
    } else {
        TextInput(stringResource(R.string.field_city), f.city, KeyboardCapitalization.Words) { v -> vm.update { it.copy(city = v) } }
    }
    OutlinedTextField(
        value = f.contact,
        onValueChange = { v -> vm.update { it.copy(contact = v.take(40)) } },
        label = { Text(stringResource(R.string.field_contact)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = f.notes,
        onValueChange = { v -> vm.update { it.copy(notes = v.take(1000)) } },
        label = { Text(stringResource(R.string.field_notes)) },
        minLines = 3,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatePicker(br: BrazilLocations, code: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = br.state(code)
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = current?.let { "${it.name} (${it.code})" } ?: code,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.field_state)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            br.states.forEach { st ->
                DropdownMenuItem(
                    text = { Text("${st.name} (${st.code})") },
                    onClick = { open = false; onSelect(st.code) },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

/** Cidade com sugestões do estado escolhido (sem acento, prefixo primeiro); nome livre continua aceito. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CityPicker(br: BrazilLocations, state: String, city: String, onChange: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val hasState = br.cities(state).isNotEmpty()
    val suggestions = remember(state, city) { if (hasState) br.search(state, city, limit = 30) else emptyList() }
    val exact = hasState && br.canonical(state, city) == city.trim()
    val open = focused && hasState && suggestions.isNotEmpty() && !exact
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { }) {
        OutlinedTextField(
            value = city,
            onValueChange = { onChange(it.take(60)) },
            label = { Text(stringResource(R.string.field_city)) },
            enabled = hasState || city.isNotBlank(),
            // Sem aviso quando a cidade bate com a lista oficial.
            supportingText = if (exact) null else {
                {
                    Text(
                        stringResource(
                            when {
                                !hasState -> R.string.city_pick_state_first
                                city.isNotBlank() && suggestions.isEmpty() -> R.string.city_no_match
                                else -> R.string.city_free_text
                            },
                        ),
                    )
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
                .onFocusChanged { focused = it.isFocused },
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { focused = false }) {
            suggestions.forEach { name ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = { onChange(name) },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

@Composable
private fun PriceField(f: DetailsForm, vm: DetailsViewModel, showError: Boolean, onDone: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (!f.priceValid) runCatching { first.requestFocus() } }
    GroupedNumberField(
        label = stringResource(R.string.field_price),
        digits = f.price,
        parse = VehicleInput::priceDigits,
        isError = showError && !f.priceValid,
        supporting = if (!f.priceValid) stringResource(if (showError) R.string.step_price_needed else R.string.required) else null,
        leading = {
            Box {
                TextButton(onClick = { menu = true }) {
                    Text(f.currency)
                    Icon(Icons.Outlined.ArrowDropDown, stringResource(R.string.currency))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    VehicleInput.currencyChoices(f.currency).forEach { code ->
                        DropdownMenuItem(text = { Text(code) }, onClick = { menu = false; vm.update { it.copy(currency = code) } })
                    }
                }
            }
        },
        imeAction = ImeAction.Done,
        onDone = onDone,
        modifier = Modifier.focusRequester(first),
        onDigits = { d -> vm.update { it.copy(price = d) } },
    )
}

/** Campo numérico exibido com separador de milhar do idioma; o estado guarda só os dígitos. */
@Composable
private fun GroupedNumberField(
    label: String,
    digits: String,
    parse: (String) -> String,
    onDigits: (String) -> Unit,
    suffix: String? = null,
    isError: Boolean = false,
    supporting: String? = null,
    leading: (@Composable () -> Unit)? = null,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var field by remember { mutableStateOf(VehicleInput.group(digits).let { TextFieldValue(it, TextRange(it.length)) }) }
    OutlinedTextField(
        value = field,
        onValueChange = { v ->
            val d = parse(v.text)
            val g = VehicleInput.group(d)
            field = TextFieldValue(g, TextRange(g.length))
            onDigits(d)
        },
        label = { Text(label) },
        leadingIcon = leading,
        suffix = suffix?.let { { Text(it) } },
        isError = isError,
        supportingText = supporting?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun TextInput(
    label: String,
    value: String,
    capitalization: KeyboardCapitalization,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(60)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = capitalization, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Highlights(f: DetailsForm, vm: DetailsViewModel) {
    val suggestions = stringArrayResource(
        when (f.type) {
            VehicleType.CAR -> R.array.highlights_car
            VehicleType.MOTORCYCLE -> R.array.highlights_motorcycle
            VehicleType.TRUCK -> R.array.highlights_truck
            VehicleType.VAN -> R.array.highlights_van
        },
    ).toList()
    val custom = f.highlights.filter { h -> suggestions.none { it.equals(h, ignoreCase = true) } }
    var draft by rememberSaveable { mutableStateOf("") }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        suggestions.forEach { s ->
            FilterChip(colors = adCarChipColors(), selected = f.highlights.any { it.equals(s, ignoreCase = true) }, onClick = { vm.toggleHighlight(s) }, label = { Text(s) })
        }
        custom.forEach { c ->
            val removeLabel = stringResource(R.string.remove_highlight, c)
            InputChip(
                selected = true,
                onClick = { vm.toggleHighlight(c) },
                label = { Text(c) },
                trailingIcon = { Icon(Icons.Outlined.Close, removeLabel, Modifier.size(18.dp)) },
            )
        }
    }
    val addDraft = { if (draft.isNotBlank()) { vm.toggleHighlight(draft); draft = "" } }
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it.take(40) },
        label = { Text(stringResource(R.string.add_highlight)) },
        singleLine = true,
        trailingIcon = { TextButton(onClick = addDraft, enabled = draft.isNotBlank()) { Text(stringResource(R.string.add)) } },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { addDraft() }),
        modifier = Modifier.fillMaxWidth(),
    )
}
