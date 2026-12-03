package com.asl.wallet.feature.recharge.ui

import com.asl.wallet.core.designsystem.component.keyboardAware
import androidx.compose.foundation.layout.imePadding
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.material3.Icon
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.asl.wallet.core.common.format.AmountInWords
import com.asl.wallet.core.common.format.Money
import com.asl.wallet.core.designsystem.component.AlertBanner
import com.asl.wallet.core.designsystem.component.AlertKind
import com.asl.wallet.core.designsystem.component.AmountCard
import com.asl.wallet.core.designsystem.component.AslButton
import com.asl.wallet.core.designsystem.component.AslButtonStyle
import com.asl.wallet.core.designsystem.component.AslCard
import com.asl.wallet.core.designsystem.component.AslPrimaryButton
import com.asl.wallet.core.designsystem.component.AslTextField
import com.asl.wallet.core.designsystem.component.AslTopBar
import com.asl.wallet.core.designsystem.component.BigIcon
import com.asl.wallet.core.designsystem.component.reduceMotion
import com.asl.wallet.core.designsystem.component.Divider
import com.asl.wallet.core.designsystem.component.HelpCard
import com.asl.wallet.core.designsystem.component.KeyValue
import com.asl.wallet.core.designsystem.component.KeyValueList
import com.asl.wallet.core.designsystem.component.ListCard
import com.asl.wallet.core.designsystem.component.ListRow
import com.asl.wallet.core.designsystem.component.ProcessingScreen
import com.asl.wallet.core.designsystem.component.BillLabels
import com.asl.wallet.core.designsystem.component.BillReceipt
import com.asl.wallet.core.designsystem.component.ReceiptCard
import com.asl.wallet.core.designsystem.component.ResultKind
import com.asl.wallet.core.designsystem.component.ResultView
import com.asl.wallet.core.designsystem.component.SectionHeader
import com.asl.wallet.core.designsystem.component.SegmentedControl
import com.asl.wallet.core.designsystem.component.ShopInfo
import com.asl.wallet.core.designsystem.component.SkeletonRow
import com.asl.wallet.core.designsystem.component.SlideToConfirm
import com.asl.wallet.core.designsystem.component.StatePresets
import com.asl.wallet.core.designsystem.component.StateView
import com.asl.wallet.core.designsystem.component.Status
import com.asl.wallet.core.designsystem.component.StatusPill
import com.asl.wallet.core.designsystem.component.TransactionRow
import com.asl.wallet.core.designsystem.icon.AslIcons
import com.asl.wallet.core.designsystem.receipt.ReceiptDoc
import com.asl.wallet.core.designsystem.receipt.ReceiptExport
import com.asl.wallet.core.designsystem.theme.AslGradients
import com.asl.wallet.core.designsystem.theme.AslShapes
import com.asl.wallet.core.designsystem.theme.AslTheme
import com.asl.wallet.core.network.UiError
import com.asl.wallet.core.network.safeServerMessage
import com.asl.wallet.core.security.ui.SecureScreen
import com.asl.wallet.core.security.ui.findActivity
import com.asl.wallet.feature.recharge.R
import com.asl.wallet.feature.recharge.domain.Operator
import com.asl.wallet.feature.recharge.domain.Plan
import com.asl.wallet.feature.recharge.domain.ROffer
import com.asl.wallet.feature.recharge.domain.RechargeOutcome
import com.asl.wallet.feature.recharge.domain.RechargeRules
import com.asl.wallet.feature.recharge.domain.RechargeReceipt
import com.asl.wallet.feature.recharge.domain.RechargeStatus
import com.asl.wallet.feature.recharge.domain.RechargeType
import java.math.BigDecimal

// ---------------------------------------------------------------- shared bits

@Composable
private fun Scaffold(
    title: String,
    onBack: (() -> Unit)?,
    secure: Boolean = false,
    close: Boolean = false,
    bottom: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = AslTheme.colors
    if (secure) SecureScreen()
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().keyboardAware()) {
        AslTopBar(title, onBack = onBack, closeIcon = close)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)
                .then(if (bottom == null) Modifier.navigationBarsPadding() else Modifier),
            verticalArrangement = Arrangement.spacedBy(12.dp), content = content,
        )
        if (bottom != null) Column(Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = bottom)
    }
}

@Composable
private fun errorText(e: UiError): String = when (e) {
    is UiError.Server -> e.message
    UiError.NoInternet -> stringResource(R.string.r_offline)
    UiError.Timeout -> stringResource(R.string.r_timeout)
    else -> stringResource(R.string.r_generic)
}

@Composable
private fun Note(text: String) = Text(text, style = AslTheme.type.caption, color = AslTheme.colors.textSecondary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

/**
 * A modern empty state: a gradient icon that pops in and gently floats, inside a soft pulsing halo, with a title and
 * message. Used when there are no R-Offers / no plans. Still (no motion) when the phone's "remove animations" is on.
 */
@Composable
private fun RechargeEmpty(icon: ImageVector, colors: List<Color>, title: String, message: String) {
    val c = AslTheme.colors
    val still = reduceMotion()
    // Pop + fade in on appear.
    val enter = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) enter.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 260f)) }
    // Continuous gentle float and an expanding halo ring.
    val loop = if (still) null else rememberInfiniteTransition(label = "empty")
    val floatY = loop?.animateFloat(-6f, 6f, infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "floatY")?.value ?: 0f
    val pulse = loop?.animateFloat(0f, 1f, infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "pulse")?.value ?: 0f
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(140.dp).graphicsLayer {
                alpha = enter.value
                val s = 0.82f + 0.18f * enter.value
                scaleX = s; scaleY = s
                translationY = floatY * density
            },
        ) {
            if (!still) Box(
                Modifier.size(104.dp).graphicsLayer {
                    val p = 0.75f + pulse * 0.7f
                    scaleX = p; scaleY = p
                    alpha = (1f - pulse) * 0.22f
                }.background(Brush.radialGradient(colors), CircleShape),
            )
            BigIcon(icon, colors, size = 84.dp)
        }
        Text(title, style = AslTheme.type.headline, color = c.textPrimary, textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { alpha = enter.value })
        Text(message, style = AslTheme.type.body, color = c.textSecondary, textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { alpha = enter.value })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AslTheme.colors.surface, shape = AslShapes.sheet) {
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

private fun rupees(a: Int) = Money.format(a.toLong())
private fun rupees(a: BigDecimal?) = a?.let { Money.format(it) } ?: "—"

/** Phone's own contact picker for one phone number: no contacts permission, nothing else is read. */
private class PickPhone : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit) = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = intent?.data?.takeIf { resultCode == Activity.RESULT_OK }
}

private fun readPhone(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()

// ---------------------------------------------------------------- 5.1–5.19

@Composable
fun RechargeScreen(
    startType: RechargeType,
    shop: ShopInfo,
    onBack: () -> Unit,
    onAddMoney: () -> Unit,
    onFundRequest: () -> Unit,
    onCallSupport: () -> Unit,
    onWhatsAppSupport: () -> Unit,
    vm: RechargeViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(startType) { vm.start(startType) }
    when (s.page) {
        Page.Form -> FormPage(s, vm, onBack)
        Page.Plans -> { BackHandler(onBack = vm::closePlans); PlansPage(s, vm) }
        Page.ROffers -> { BackHandler(onBack = vm::closeROffers); ROffersPage(s, vm) }
        Page.Review -> { BackHandler(onBack = vm::backToForm); ReviewPage(s, vm, onAddMoney, onFundRequest) }
        Page.Processing -> {
            SecureScreen()
            BackHandler {}
            ProcessingScreen(
                stringResource(R.string.r_title), stringResource(R.string.r_recharging, rupees(s.amount ?: 0)), stringResource(R.string.r_dont_close),
                listOf(stringResource(R.string.r_step_debit), stringResource(R.string.r_step_sending, s.operator?.name.orEmpty()), stringResource(R.string.r_step_done)),
                current = 1, colors = AslGradients.Service.Recharge.colors, icon = if (s.type == RechargeType.Dth) AslIcons.Tv else AslIcons.Phone,
            )
        }
        Page.Result -> ResultPage(s, vm, shop, onBack, onCallSupport, onWhatsAppSupport)
    }
}

@Composable
private fun FormPage(s: RechargeState, vm: RechargeViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var operatorSheet by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(PickPhone()) { uri -> uri?.let { readPhone(context, it) }?.let(vm::onNumber) }
    val mobile = s.type == RechargeType.Mobile
    val dthOff = !mobile && !s.dthAvailable

    Scaffold(stringResource(R.string.r_title), onBack, bottom = if (dthOff) null else ({
        AslPrimaryButton(stringResource(R.string.r_continue), vm::review)
    })) {
        SegmentedControl(listOf(stringResource(R.string.r_mobile), stringResource(R.string.r_dth)), if (mobile) 0 else 1, { vm.setType(if (it == 0) RechargeType.Mobile else RechargeType.Dth) })
        if (dthOff) {
            StateView(AslIcons.Tv, StatePresets.offlineColors, stringResource(R.string.r_dth_na), stringResource(R.string.r_dth_na_msg)) {
                AslPrimaryButton(stringResource(R.string.r_try_again), vm::loadOperators, loading = s.listsLoading, icon = AslIcons.Refresh)
                AslButton(stringResource(R.string.r_mobile_recharge), { vm.setType(RechargeType.Mobile) }, Modifier.fillMaxWidth(), style = AslButtonStyle.Outline)
            }
            return@Scaffold
        }
        if (mobile) MobileFields(s, vm, onPickContact = { runCatching { pick.launch(Unit) } }, onChangeOperator = { vm.loadOperators(); operatorSheet = true })
        else DthFields(s, vm)

        if (s.number.isEmpty() && s.recent.isNotEmpty()) {
            SectionHeader(stringResource(R.string.r_recent))
            ListCard {
                s.recent.forEachIndexed { i, r ->
                    if (i > 0) Divider()
                    TransactionRow(
                        initials = r.operator.take(2).uppercase(), colors = if (r.type == RechargeType.Dth) AslGradients.Service.Wallet.colors else AslGradients.Service.Bills.colors,
                        title = r.number + " · " + r.operator,
                        subtitle = listOf(r.date, Money.format(r.amount, showPaise = false)).filter { it.isNotBlank() }.joinToString(" · "),
                        amount = "", statusText = statusLabel(r.status), status = r.status.pill(), onClick = { vm.repeat(r) },
                    )
                }
            }
            Note(stringResource(R.string.r_repeat_hint))
        }
    }
    if (operatorSheet) OperatorSheet(s.lists?.mobile.orEmpty(), s.listsLoading, s.operator, onPick = { vm.chooseOperator(it); operatorSheet = false }, retry = vm::loadOperators) { operatorSheet = false }
}

@Composable
private fun statusLabel(st: RechargeStatus) = stringResource(when (st) { RechargeStatus.Success -> R.string.r_success; RechargeStatus.Pending -> R.string.r_pending; RechargeStatus.Failed -> R.string.r_failed })
private fun RechargeStatus.pill() = when (this) { RechargeStatus.Success -> Status.Success; RechargeStatus.Pending -> Status.Pending; RechargeStatus.Failed -> Status.Failed }

@Composable
private fun MobileFields(s: RechargeState, vm: RechargeViewModel, onPickContact: () -> Unit, onChangeOperator: () -> Unit) {
    val c = AslTheme.colors
    AslTextField(
        s.number, vm::onNumber, stringResource(R.string.r_mobile_no), placeholder = stringResource(R.string.r_mobile_ph), keyboardType = KeyboardType.Phone, maxLength = 10,
        trailingIcon = AslIcons.Contacts, onTrailingClick = onPickContact, trailingLabel = stringResource(R.string.r_pick_contact),
        error = if ((s.showErrors || s.number.length == 10) && !s.numberOk) stringResource(R.string.r_mobile_bad) else null,
    )
    when (val d = s.detect) {
        Detect.Idle -> Unit
        Detect.Loading -> Row(verticalAlignment = Alignment.CenterVertically) { SkeletonRow(Modifier.weight(1f)) }
        is Detect.Found -> OperatorLine(s.operator?.name.orEmpty(), d.circle, AslIcons.Phone, AslGradients.Service.Bills.colors, onChangeOperator)
        Detect.NotFound -> {
            AlertBanner(AlertKind.Pending, stringResource(R.string.r_op_not_found), message = stringResource(R.string.r_op_not_found_msg))
            AslButton(stringResource(R.string.r_choose_operator), onChangeOperator, Modifier.fillMaxWidth(), icon = AslIcons.Chevron)
        }
        is Detect.Error -> {
            AlertBanner(AlertKind.Error, errorText(d.e))
            AslButton(stringResource(R.string.r_try_again), vm::retryDetect, Modifier.fillMaxWidth(), style = AslButtonStyle.Outline, icon = AslIcons.Refresh)
        }
    }
    if (s.showErrors && s.numberOk && s.operator == null) Text(stringResource(R.string.r_operator_needed), style = AslTheme.type.caption, color = c.error)
    if (s.operator != null) {
        AslTextField(s.amountText, vm::onAmount, stringResource(R.string.r_amount), keyboardType = KeyboardType.Number, maxLength = 5,
            error = if (s.showErrors && s.amount == null) stringResource(R.string.r_amount_bad) else null)
        s.plan?.let { p -> AlertBanner(AlertKind.Info, stringResource(R.string.r_plan_line, rupees(p.amount), p.validity), message = p.description.lineSequence().firstOrNull()) }
        AslButton(stringResource(R.string.r_browse_plans), vm::openPlans, Modifier.fillMaxWidth(), style = AslButtonStyle.Outline, icon = AslIcons.Search)
        // R-Offer: every mobile operator except Jio exposes per-number offers.
        s.operator?.let { op -> if (RechargeRules.hasROffers(op)) AslButton(stringResource(R.string.r_roffers), vm::openROffers, Modifier.fillMaxWidth(), style = AslButtonStyle.Outline, icon = AslIcons.Star) }
        Note(stringResource(R.string.r_or_type))
    }
}

@Composable
private fun OperatorLine(name: String, sub: String?, icon: ImageVector, colors: List<androidx.compose.ui.graphics.Color>, onChange: (() -> Unit)?) {
    ListCard {
        ListRow(name, subtitle = sub, icon = icon, iconColors = colors, onClick = onChange,
            trailing = { if (onChange != null) Text(stringResource(R.string.r_change), style = AslTheme.type.label, color = AslTheme.colors.primary) })
    }
}

/** Operator logo from the API (`opt_icon`). Falls back to [fallback] when there's no URL or the image can't load. */
@Composable
private fun OperatorLogo(op: Operator, fallback: ImageVector, size: androidx.compose.ui.unit.Dp) {
    val c = AslTheme.colors
    Box(
        Modifier.size(size).clip(AslShapes.chip).background(Color.White).border(1.dp, c.outline, AslShapes.chip),
        contentAlignment = Alignment.Center,
    ) {
        if (op.iconUrl != null) {
            AsyncImage(
                model = op.iconUrl, contentDescription = op.name, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(5.dp),
                error = rememberVectorPainter(fallback), fallback = rememberVectorPainter(fallback),
            )
        } else {
            Icon(fallback, null, tint = c.textSecondary, modifier = Modifier.padding(6.dp))
        }
    }
}

/** A horizontal strip of selectable operator tiles (logo + name), used for DTH where there's no auto-detect. */
@Composable
private fun OperatorChips(ops: List<Operator>, selected: Operator?, fallback: ImageVector, onSelect: (Operator) -> Unit) {
    val c = AslTheme.colors
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
        items(ops, key = { it.code }) { o ->
            val on = o.code == selected?.code
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.width(82.dp).clip(AslShapes.card)
                    .background(if (on) c.primary.copy(alpha = 0.08f) else c.surface, AslShapes.card)
                    .border(1.5.dp, if (on) c.primary else c.outline, AslShapes.card)
                    .clickable(role = Role.RadioButton) { onSelect(o) }
                    .padding(vertical = 10.dp, horizontal = 6.dp),
            ) {
                OperatorLogo(o, fallback, 44.dp)
                Text(o.name, style = AslTheme.type.caption, color = if (on) c.primary else c.textPrimary,
                    maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun DthFields(s: RechargeState, vm: RechargeViewModel) {
    val c = AslTheme.colors
    val ops = s.lists?.dth.orEmpty()
    when {
        s.listsLoading && ops.isEmpty() -> repeat(2) { SkeletonRow() }
        s.listsError != null && ops.isEmpty() -> {
            AlertBanner(AlertKind.Error, errorText(s.listsError))
            AslButton(stringResource(R.string.r_try_again), vm::loadOperators, Modifier.fillMaxWidth(), style = AslButtonStyle.Outline, icon = AslIcons.Refresh)
            return
        }
    }
    if (ops.isNotEmpty()) {
        SectionHeader(stringResource(R.string.r_dth_operator))
        OperatorChips(ops, s.operator, AslIcons.Tv) { vm.chooseOperator(it) }
        if (s.showErrors && s.operator == null) Text(stringResource(R.string.r_operator_needed), style = AslTheme.type.caption, color = c.error)
    }
    AslTextField(s.number, vm::onNumber, stringResource(R.string.r_subscriber_id), keyboardType = KeyboardType.Number, maxLength = 20,
        error = if (s.showErrors && !s.numberOk) stringResource(R.string.r_subscriber_bad) else null)
    Note(stringResource(R.string.r_subscriber_hint))
    when (val d = s.dth) {
        DthInfo.Idle -> AslButton(stringResource(R.string.r_get_details), vm::getDthDetails, Modifier.fillMaxWidth(), style = AslButtonStyle.Outline, icon = AslIcons.Search, enabled = s.operator != null && s.numberOk)
        DthInfo.Loading -> { repeat(2) { SkeletonRow() }; Note(stringResource(R.string.r_getting_details)) }
        is DthInfo.Found -> AslCard { KeyValueList(listOfNotNull(
            d.c.name?.let { KeyValue(stringResource(R.string.r_customer), it) },
            d.c.pack?.let { KeyValue(stringResource(R.string.r_pack), it) },
            d.c.status?.let { KeyValue(stringResource(R.string.r_status), it) },
            d.c.balance?.let { KeyValue(stringResource(R.string.r_dth_balance), rupees(it)) },
            d.c.monthly?.let { KeyValue(stringResource(R.string.r_monthly), rupees(it)) },
            d.c.nextRecharge?.let { KeyValue(stringResource(R.string.r_next_recharge), it) },
        )) }
        is DthInfo.NotFound -> AlertBanner(AlertKind.Pending, stringResource(R.string.r_details_not_found), message = d.reason ?: stringResource(R.string.r_details_not_found_msg))
        DthInfo.Unavailable -> {
            AlertBanner(AlertKind.Info, stringResource(R.string.r_details_down), message = stringResource(R.string.r_details_down_msg))
            AslButton(stringResource(R.string.r_try_again), vm::getDthDetails, Modifier.fillMaxWidth(), style = AslButtonStyle.Outline, compact = true, icon = AslIcons.Refresh)
        }
        DthInfo.Soon -> AlertBanner(AlertKind.Info, stringResource(R.string.r_details_soon), message = stringResource(R.string.r_details_soon_msg))
    }
    // One clear amount input: a labelled field with a placeholder; the big preview shows only after typing,
    // so it confirms the amount instead of looking like a second empty box (client feedback, 3 Dec 2026).
    SectionHeader(stringResource(R.string.r_amount))
    AslTextField(s.amountText, vm::onAmount, stringResource(R.string.r_amount), placeholder = stringResource(R.string.r_amount_ph),
        keyboardType = KeyboardType.Number, maxLength = 5,
        error = if (s.showErrors && s.amount == null) stringResource(R.string.r_amount_bad) else null)
    s.amount?.let { AmountCard(BigDecimal(it), compact = true) }
}

@Composable
private fun OperatorSheet(ops: List<Operator>, loading: Boolean, current: Operator?, onPick: (Operator) -> Unit, retry: () -> Unit, onDismiss: () -> Unit) = Sheet(onDismiss) {
    Text(stringResource(R.string.r_choose_operator), style = AslTheme.type.title, color = AslTheme.colors.textPrimary)
    when {
        loading -> repeat(3) { SkeletonRow() }
        ops.isEmpty() -> {
            Text(stringResource(R.string.r_ops_na), style = AslTheme.type.body, color = AslTheme.colors.textSecondary)
            AslButton(stringResource(R.string.r_try_again), retry, Modifier.fillMaxWidth(), style = AslButtonStyle.Outline, icon = AslIcons.Refresh)
        }
        else -> ListCard {
            ops.forEachIndexed { i, o ->
                if (i > 0) Divider()
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { onPick(o) }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OperatorLogo(o, AslIcons.Phone, 36.dp)
                    Text(o.name, style = AslTheme.type.body, color = AslTheme.colors.textPrimary, modifier = Modifier.weight(1f))
                    if (o.code == current?.code) Icon(AslIcons.Check, null, tint = AslTheme.colors.primary)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 5.4–5.5 plans

@Composable
private fun PlansPage(s: RechargeState, vm: RechargeViewModel) {
    val c = AslTheme.colors
    var details by remember { mutableStateOf<Plan?>(null) }
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().keyboardAware()) {
        AslTopBar(stringResource(R.string.r_plans_title, s.operator?.name.orEmpty()), onBack = vm::closePlans)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AslTextField(s.planQuery, vm::onPlanQuery, stringResource(R.string.r_search_plans), trailingIcon = AslIcons.Search)
            if (s.planQuery.isBlank() && s.plans.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(s.plans) { i, g ->
                    val on = i == s.planGroup
                    Text(
                        g.name, style = AslTheme.type.label, color = if (on) androidx.compose.ui.graphics.Color.White else c.textPrimary, maxLines = 1,
                        modifier = Modifier.background(if (on) c.primary else c.surface, AslShapes.pill).border(1.dp, if (on) c.primary else c.outline, AslShapes.pill)
                            .clickable(role = Role.Tab) { vm.onPlanGroup(i) }.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
        when {
            s.plansLoading -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { repeat(5) { SkeletonRow() } }
            s.plansError != null -> Column(Modifier.padding(16.dp)) {
                StateView(AslIcons.WifiOff, StatePresets.offlineColors, stringResource(R.string.r_plans_error), errorText(s.plansError)) {
                    AslPrimaryButton(stringResource(R.string.r_try_again), vm::retryPlans, icon = AslIcons.Refresh)
                }
            }
            s.visiblePlans.isEmpty() -> if (s.plans.isEmpty())
                RechargeEmpty(AslIcons.Phone, StatePresets.emptyColors, stringResource(R.string.r_no_plans_title), stringResource(R.string.r_no_plans))
            else
                RechargeEmpty(AslIcons.Search, StatePresets.offlineColors, stringResource(R.string.r_no_plan_match_title), stringResource(R.string.r_no_plan_match))
            else -> LazyColumn(Modifier.fillMaxWidth().imePadding().navigationBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(s.visiblePlans, key = { "${it.category}-${it.amount}-${it.validity}" }) { p -> PlanCard(p, onClick = { details = p }) }
            }
        }
    }
    details?.let { p ->
        Sheet({ details = null }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(rupees(p.amount), style = AslTheme.type.amountDisplay, color = c.textPrimary, modifier = Modifier.weight(1f))
                StatusPill(p.validity, Status.Info)
            }
            Text(p.category, style = AslTheme.type.caption, color = c.textSecondary)
            Text(p.description, style = AslTheme.type.body, color = c.textPrimary, modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()))
            AslPrimaryButton(stringResource(R.string.r_choose_plan), { details = null; vm.pickPlan(p) })
        }
    }
}

@Composable
private fun PlanCard(p: Plan, onClick: () -> Unit) {
    val c = AslTheme.colors
    Box(Modifier.fillMaxWidth().background(c.surface, AslShapes.card).border(1.dp, c.outline, AslShapes.card).clickable(role = Role.Button, onClick = onClick).padding(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(rupees(p.amount), style = AslTheme.type.bodyStrong, color = c.textPrimary, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.r_choose), style = AslTheme.type.label, color = c.primary)
            }
            Text(stringResource(R.string.r_validity, p.validity), style = AslTheme.type.label, color = c.textPrimary)
            Text(p.description, style = AslTheme.type.caption, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---------------------------------------------------------------- R-Offers (per-number offers, every operator except Jio)

@Composable
private fun ROffersPage(s: RechargeState, vm: RechargeViewModel) {
    val c = AslTheme.colors
    var details by remember { mutableStateOf<ROffer?>(null) }
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().keyboardAware()) {
        AslTopBar(stringResource(R.string.r_roffers_title, s.operator?.name.orEmpty()), onBack = vm::closeROffers)
        Note(stringResource(R.string.r_roffers_for, s.number))
        when {
            s.roffersLoading -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { repeat(5) { SkeletonRow() } }
            s.roffersError != null -> Column(Modifier.padding(16.dp)) {
                StateView(AslIcons.WifiOff, StatePresets.offlineColors, stringResource(R.string.r_roffers_error), errorText(s.roffersError)) {
                    AslPrimaryButton(stringResource(R.string.r_try_again), vm::retryROffers, icon = AslIcons.Refresh)
                }
            }
            s.roffers.isEmpty() -> RechargeEmpty(AslIcons.Star, AslGradients.earnings,
                stringResource(R.string.r_no_roffers_title), stringResource(R.string.r_no_roffers))
            else -> LazyColumn(Modifier.fillMaxWidth().imePadding().navigationBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(s.roffers, key = { "${it.amount}-${it.description}" }) { o -> ROfferCard(o, onClick = { details = o }) }
            }
        }
    }
    details?.let { o ->
        Sheet({ details = null }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(rupees(o.amount), style = AslTheme.type.amountDisplay, color = c.textPrimary, modifier = Modifier.weight(1f))
                o.commission?.let { StatusPill(stringResource(R.string.r_commission, rupees(it)), Status.Success) }
            }
            if (o.description.isNotBlank()) Text(o.description, style = AslTheme.type.bodyStrong, color = c.textPrimary)
            Text(o.longDesc.ifBlank { o.description }, style = AslTheme.type.body, color = c.textPrimary, modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()))
            AslPrimaryButton(stringResource(R.string.r_use_offer), { details = null; vm.pickROffer(o) })
        }
    }
}

@Composable
private fun ROfferCard(o: ROffer, onClick: () -> Unit) {
    val c = AslTheme.colors
    Box(Modifier.fillMaxWidth().background(c.surface, AslShapes.card).border(1.dp, c.outline, AslShapes.card).clickable(role = Role.Button, onClick = onClick).padding(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(rupees(o.amount), style = AslTheme.type.bodyStrong, color = c.textPrimary, modifier = Modifier.weight(1f))
                o.commission?.let { Text(stringResource(R.string.r_commission, rupees(it)), style = AslTheme.type.label, color = c.primary) }
            }
            if (o.description.isNotBlank()) Text(o.description, style = AslTheme.type.caption, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---------------------------------------------------------------- 5.6, 5.11, 5.18 review

@Composable
private fun ReviewPage(s: RechargeState, vm: RechargeViewModel, onAddMoney: () -> Unit, onFundRequest: () -> Unit) {
    val mobile = s.type == RechargeType.Mobile
    val amount = s.amount ?: 0
    Scaffold(stringResource(R.string.r_review), vm::backToForm, secure = true, bottom = {
        val short = s.shortBy
        when {
            s.balanceLoading -> AslPrimaryButton(stringResource(R.string.r_checking_balance), {}, loading = true)
            s.balanceError != null -> AslPrimaryButton(stringResource(R.string.r_try_again), vm::review, icon = AslIcons.Refresh)
            short != null -> {
                AslPrimaryButton(stringResource(R.string.r_add_money), onAddMoney, icon = AslIcons.Plus)
                AslButton(stringResource(R.string.r_fund_request), onFundRequest, Modifier.fillMaxWidth(), style = AslButtonStyle.Outline)
            }
            else -> SlideToConfirm(stringResource(R.string.r_slide, rupees(amount)), vm::confirm, resetKey = s.page)
        }
    }) {
        AslCard { KeyValueList(listOfNotNull(
            KeyValue(stringResource(if (mobile) R.string.r_mobile else R.string.r_subscriber_id), s.number),
            KeyValue(stringResource(R.string.r_operator), "${s.operator?.name.orEmpty()} · ${stringResource(if (mobile) R.string.r_prepaid else R.string.r_dth)}"),
            s.plan?.let { KeyValue(stringResource(R.string.r_plan), it.validity) },
            s.balance?.let { KeyValue(stringResource(R.string.r_pay_from), stringResource(R.string.r_wallet_amount, rupees(it))) },
            KeyValue(stringResource(R.string.r_amount), rupees(amount), total = true),
        )) }
        s.shortBy?.let { short ->
            AlertBanner(AlertKind.Error, stringResource(R.string.r_low_balance, rupees(s.balance)), message = stringResource(R.string.r_low_balance_msg, rupees(short)), icon = AslIcons.Wallet)
        } ?: AlertBanner(AlertKind.Info, stringResource(if (mobile) R.string.r_check_number else R.string.r_check_id), message = stringResource(R.string.r_no_reverse), icon = AslIcons.Shield)
        s.balanceError?.let { AlertBanner(AlertKind.Error, errorText(it)) }
    }
}

// ---------------------------------------------------------------- 5.8–5.10 results

@Composable
private fun ResultPage(s: RechargeState, vm: RechargeViewModel, shop: ShopInfo, onHome: () -> Unit, onCall: () -> Unit, onWhatsApp: () -> Unit) {
    val title = stringResource(R.string.r_receipt)
    BackHandler { vm.again(keepDetails = false) }
    val o = s.outcome ?: return
    // Every outcome prints the same bill as Reports, stamped Success / Pending / Failed.
    val (status, word) = when (o) {
        is RechargeOutcome.Done -> Status.Success to stringResource(R.string.r_success)
        is RechargeOutcome.Pending -> Status.Pending to stringResource(R.string.r_pending)
        is RechargeOutcome.Failed -> Status.Failed to stringResource(R.string.r_failed)
    }
    val receipt = when (o) { is RechargeOutcome.Done -> o.receipt; is RechargeOutcome.Pending -> o.receipt; is RechargeOutcome.Failed -> o.receipt }
    val extra = if (o is RechargeOutcome.Failed) listOf(
        stringResource(R.string.r_amount) to stringResource(if (o.debited) R.string.r_returned else R.string.r_not_taken, rupees(receipt.amount)),
        stringResource(R.string.r_reason) to (o.reason?.let(::safeServerMessage) ?: stringResource(R.string.r_reason_unknown)),
    ) else emptyList()
    val doc = receiptDoc(receipt, word, extra)
    Scaffold(title, { vm.again(false) }, secure = true, close = o is RechargeOutcome.Done, bottom = {
        when (o) {
            is RechargeOutcome.Done -> {
                AslPrimaryButton(stringResource(R.string.r_another), { vm.again(false) })
                AslButton(stringResource(R.string.r_home), onHome, Modifier.fillMaxWidth(), style = AslButtonStyle.Outline, icon = AslIcons.Home)
            }
            is RechargeOutcome.Pending -> AslPrimaryButton(stringResource(R.string.r_back_recharge), { vm.again(false) })
            is RechargeOutcome.Failed -> {
                AslPrimaryButton(stringResource(R.string.r_try_again), { vm.again(keepDetails = true) })
                AslButton(stringResource(R.string.r_home), onHome, Modifier.fillMaxWidth(), style = AslButtonStyle.Outline)
            }
        }
    }) {
        BillReceipt(
            shop, doc, status,
            BillLabels(
                listOf(stringResource(R.string.r_share), stringResource(R.string.r_pdf), stringResource(R.string.r_print), stringResource(R.string.r_help)),
                stringResource(R.string.r_share_title), stringResource(R.string.r_print_title), stringResource(R.string.r_print_thermal), stringResource(R.string.r_print_a4),
            ),
            fileName = "ASL-recharge.pdf", onHelp = onCall,
            amountWords = AmountInWords.english(receipt.amount), barcodeSeed = receipt.txnId,
            voice = if (o is RechargeOutcome.Done) stringResource(R.string.r_voice, receipt.operator, com.asl.wallet.core.designsystem.component.spokenRupees(receipt.amount)) else null,
        )
        if (o is RechargeOutcome.Pending) {
            AlertBanner(AlertKind.Pending, stringResource(R.string.r_held), message = stringResource(R.string.r_held_msg))
            HelpCard(onComplaint = onCall, onWhatsApp = onWhatsApp, onCall = onCall, title = stringResource(R.string.r_need_help))
        }
    }
}

/** Receipts show the customer's full mobile / subscriber number (client request — matches the Recharge Report). */
@Composable
private fun receiptDoc(r: RechargeReceipt, status: String, extra: List<Pair<String, String>> = emptyList()) = ReceiptDoc(
    title = stringResource(if (r.type == RechargeType.Mobile) R.string.r_mobile_recharge else R.string.r_dth_recharge),
    status = status,
    amount = rupees(r.amount),
    rows = listOfNotNull(
        stringResource(if (r.type == RechargeType.Mobile) R.string.r_mobile else R.string.r_subscriber_id) to r.number,
        r.customer?.let { stringResource(R.string.r_customer) to it },
        stringResource(R.string.r_operator) to r.operator,
        r.planLine?.let { stringResource(R.string.r_plan) to it },
        r.operatorRef?.let { stringResource(R.string.r_operator_ref) to it },
        r.txnId?.let { stringResource(R.string.r_txn_id) to it },
        r.time.takeIf { it.isNotBlank() }?.let { stringResource(R.string.r_date) to it },
    ) + extra,
    footer = stringResource(R.string.r_receipt_note),
)
