package com.harikrishnarao.financetracker.ui.home

import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.harikrishnarao.financetracker.ui.AppViewModelFactory
import com.harikrishnarao.financetracker.ui.Card
import com.harikrishnarao.financetracker.ui.Format
import com.harikrishnarao.financetracker.ui.HomeViewModel
import com.harikrishnarao.financetracker.ui.Notice
import com.harikrishnarao.financetracker.ui.Period
import com.harikrishnarao.financetracker.ui.Pill
import com.harikrishnarao.financetracker.ui.Progress
import com.harikrishnarao.financetracker.ui.Routes
import com.harikrishnarao.financetracker.ui.RowsDivider
import com.harikrishnarao.financetracker.ui.TxnRow
import com.harikrishnarao.financetracker.ui.theme.AmountStyle
import com.harikrishnarao.financetracker.ui.FitText
import com.harikrishnarao.financetracker.ui.analysis.AmountDialog
import androidx.compose.ui.text.style.TextAlign
import com.harikrishnarao.financetracker.ui.theme.LocalFinanceColors

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onSeeAll: () -> Unit, onSearch: () -> Unit, onOpen: (String) -> Unit, onSettings: () -> Unit) {
    val vm: HomeViewModel = viewModel(factory = AppViewModelFactory)
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editing by remember { mutableStateOf<com.harikrishnarao.financetracker.ui.AccountMoney?>(null) }
    editing?.let { m ->
        if (m.needsLimit) {
            // Once the total limit is known, what you owe is worked out from each card SMS.
            AmountDialog(
                title = "${m.label}: total credit limit (from your card statement or app)",
                initial = null,
                onDismiss = { editing = null },
            ) { vm.setCreditLimit(m.key, it); editing = null }
        } else {
            AmountDialog(
                title = if (m.isCard) "${m.label}: amount you owe now (0 if nothing)" else "${m.label}: balance right now",
                initial = m.now,
                allowZero = true,
                onDismiss = { editing = null },
            ) { vm.setBalance(m.key, it); editing = null }
        }
    }
    LifecycleResumeEffect(Unit) {
        vm.refreshBattery() // user may come back from the battery settings screen
        onPauseOrDispose { }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item { Header(s.name, s.syncText, onSettings, onSearch) }
        item { CashFlowCard(s, vm::setPeriod, onSetPayCycle = onSettings) }
        if (s.money.isNotEmpty()) item { YourMoneyCard(s) { editing = it } }

        if (s.budget > 0) {
            item {
                Card(Modifier.clickable { onOpen(Routes.BUDGET) }) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(s.budgetLabel, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Text("${Format.money(s.budgetSpent)} / ${Format.money(s.budget)}", style = MaterialTheme.typography.titleSmall)
                    }
                    Progress(s.budgetSpent.toFloat() / s.budget,
                        color = if (s.budgetSpent > s.budget) LocalFinanceColors.current.spending else MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (s.toReview > 0) {
            item {
                // Small one-line chip, so Recent Transactions stays close to the top.
                Surface(
                    onClick = onSeeAll,
                    shape = RoundedCornerShape(50),
                    color = LocalFinanceColors.current.warnBg,
                    border = BorderStroke(1.dp, LocalFinanceColors.current.warnText.copy(alpha = 0.4f)),
                ) {
                    Text(
                        "${s.toReview} to review: sort or check duplicates ›",
                        Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = LocalFinanceColors.current.warnText,
                    )
                }
            }
        }

        if (s.showChecklist) {
            item {
                Checklist(
                    s.checklist,
                    onDismiss = vm::dismissChecklist,
                    onClick = { id ->
                        when (id) {
                            "budget" -> onOpen(Routes.BUDGET)
                            "paycycle", "ownname" -> onSettings()
                            "balances" -> Unit // the "Your money" card just above has the Set buttons
                            "bills" -> onOpen(Routes.BILLS)
                            "accounts" -> onSettings()
                            "payees" -> onSeeAll()
                            "battery" -> runCatching {
                                context.startActivity(
                                    Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                        .setData(Uri.fromParts("package", context.packageName, null)),
                                )
                            }
                        }
                    },
                )
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Recent Transactions", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Pill("See all", onClick = onSeeAll)
            }
        }

        if (s.recent.isEmpty()) {
            item { Notice("No transactions in this period yet. Tap + to add a cash spend.") }
        } else {
            item {
                Card(padding = 14) {
                    s.recent.forEachIndexed { i, u ->
                        if (i > 0) RowsDivider()
                        TxnRow(u, onClick = onSeeAll)
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(name: String, syncText: String?, onSettings: () -> Unit, onSearch: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val fc = LocalFinanceColors.current
    val initials = name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "A" }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .border(BorderStroke(2.dp, Brush.linearGradient(listOf(fc.glowA, fc.glowB))), CircleShape)
                .background(Brush.linearGradient(listOf(fc.glowA.copy(alpha = 0.35f), fc.glowB.copy(alpha = 0.35f))))
                .clickable(onClick = onSettings),
            contentAlignment = Alignment.Center,
        ) {
            Text(initials, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(name.ifBlank { "Welcome" }, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (syncText != null) {
                Surface(shape = RoundedCornerShape(50), color = fc.warnBg, border = BorderStroke(1.dp, fc.warnText.copy(alpha = 0.4f))) {
                    Text(syncText, Modifier.padding(horizontal = 12.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium, color = fc.warnText)
                }
            }
        }
        Surface(shape = CircleShape, color = cs.surfaceVariant, modifier = Modifier.size(52.dp)) {
            IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, contentDescription = "Search transactions") }
        }
    }
}

@Composable
private fun CashFlowCard(s: HomeViewModel.State, onPeriod: (Period) -> Unit, onSetPayCycle: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val fc = LocalFinanceColors.current
    var menu by remember { mutableStateOf(false) }
    var explain by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(cs.surface)
            .background(Brush.radialGradient(listOf(fc.glowB.copy(alpha = 0.28f), Color.Transparent), center = Offset(900f, 0f), radius = 700f))
            .background(Brush.radialGradient(listOf(fc.glowA.copy(alpha = 0.22f), Color.Transparent), center = Offset(80f, 520f), radius = 620f))
            .border(BorderStroke(1.dp, fc.cardBorder), RoundedCornerShape(28.dp))
            .padding(22.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("CASH FLOW", style = MaterialTheme.typography.titleSmall, letterSpacing = 3.sp, color = cs.onSurfaceVariant)
                    s.rangeLabel?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
                }
                Box {
                    Pill(s.period.label, trailing = { Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(18.dp)) }) { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        Period.entries.forEach { p ->
                            if (p == Period.PAY_CYCLE && !s.payCycleSet) {
                                DropdownMenuItem(text = { Text("Set your pay cycle…") }, onClick = { menu = false; onSetPayCycle() })
                            } else {
                                DropdownMenuItem(text = { Text(p.label) }, onClick = { onPeriod(p); menu = false })
                            }
                        }
                    }
                }
            }
            // Two columns with a gap; each amount shrinks to fit, so they can never collide.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("SPENDING", style = MaterialTheme.typography.labelLarge, letterSpacing = 1.sp, color = fc.spending, fontWeight = FontWeight.SemiBold)
                    FitText(Format.rupees(s.spending), AmountStyle, Modifier.fillMaxWidth())
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("INCOME", style = MaterialTheme.typography.labelLarge, letterSpacing = 1.sp, color = fc.income, fontWeight = FontWeight.SemiBold)
                    FitText(Format.rupees(s.income), AmountStyle, Modifier.fillMaxWidth(), textAlign = TextAlign.End)
                }
            }
            Surface(shape = RoundedCornerShape(18.dp), color = fc.inset, modifier = Modifier.fillMaxWidth().clickable { explain = !explain }) {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Net Balance", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant,
                            textDecoration = TextDecoration.Underline)
                        FitText(
                            Format.rupees(s.net),
                            MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            Modifier.weight(1f),
                            color = if (s.net < 0) fc.spending else cs.onSurface,
                            textAlign = TextAlign.End,
                        )
                    }
                    s.bankNow?.let { now ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("In your bank accounts", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            Text("${Format.rupees(s.bankOpening ?: now)} → ${Format.rupees(now)}", style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (explain) {
                        Text(
                            "Net balance = income − spending for this period. Own transfers and possible duplicates are not counted. " +
                                "\"In your bank accounts\" shows the real balance at the start of the period and now, from your bank's SMS " +
                                "and the balances you entered.",
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                        )
                    }
                }
            }
            if (s.daysToSalary != null) {
                Text(
                    buildString {
                        append("${s.daysToSalary} day${if (s.daysToSalary == 1L) "" else "s"} to salary (${s.nextPayday})")
                        s.perDay?.let { append(" · about ${Format.rupees(it)}/day to spend") }
                    },
                    style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                )
            }
        }
    }
}

/** Real balances: each bank account and card, tap one to enter or correct its balance. */
@Composable
private fun YourMoneyCard(s: HomeViewModel.State, onEdit: (com.harikrishnarao.financetracker.ui.AccountMoney) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val fc = LocalFinanceColors.current
    Card(padding = 16) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("YOUR MONEY", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, letterSpacing = 3.sp, color = cs.onSurfaceVariant)
            s.bankNow?.let { Text(Format.rupees(it), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        }
        s.money.forEachIndexed { i, m ->
            if (i > 0) RowsDivider()
            Row(Modifier.fillMaxWidth().clickable { onEdit(m) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(m.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(m.note, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2)
                }
                Spacer(Modifier.width(10.dp))
                when {
                    m.now == null -> Text("Set", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                    m.isCard -> Column(horizontalAlignment = Alignment.End) {
                        Text("Owed", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text(Format.rupees(m.now ?: 0), style = MaterialTheme.typography.titleMedium, color = if ((m.now ?: 0) > 0) fc.spending else cs.onSurface)
                    }
                    else -> Text(Format.rupees(m.now ?: 0), style = MaterialTheme.typography.titleMedium,
                        color = if ((m.now ?: 0) < 0) fc.spending else cs.onSurface)
                }
            }
        }
    }
}

@Composable
private fun Checklist(items: List<com.harikrishnarao.financetracker.ui.ChecklistItem>, onDismiss: () -> Unit, onClick: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var showDone by remember { mutableStateOf(false) }
    val todo = items.filter { !it.done }
    val done = items.filter { it.done }
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = cs.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Take your first steps", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Surface(shape = CircleShape, color = cs.surfaceVariant, modifier = Modifier.size(44.dp)) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Hide checklist") }
                }
            }
            todo.forEach { item ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onClick(item.id) }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.RadioButtonUnchecked, null, tint = cs.onSurfaceVariant)
                    Spacer(Modifier.width(14.dp))
                    Text(item.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Icon(Icons.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                }
            }
            if (done.isNotEmpty()) {
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp)).clickable { showDone = !showDone }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (showDone) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                    Text("Completed (${done.size})", style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
                }
                if (showDone) {
                    done.forEach { item ->
                        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, null, tint = cs.primary)
                            Spacer(Modifier.width(14.dp))
                            Text(item.title, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
