@file:OptIn(ExperimentalLayoutApi::class)

package com.harikrishnarao.financetracker.ui.bills

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.harikrishnarao.financetracker.data.HouseholdMember
import com.harikrishnarao.financetracker.data.SharedBill
import com.harikrishnarao.financetracker.data.SharedBillPart
import com.harikrishnarao.financetracker.domain.Household
import com.harikrishnarao.financetracker.domain.MemberShare
import com.harikrishnarao.financetracker.domain.ShareStatus
import com.harikrishnarao.financetracker.domain.SplitPart
import com.harikrishnarao.financetracker.domain.SplitRule
import com.harikrishnarao.financetracker.ui.AppViewModelFactory
import com.harikrishnarao.financetracker.ui.Card
import com.harikrishnarao.financetracker.ui.FamilyBillUi
import com.harikrishnarao.financetracker.ui.FamilyViewModel
import com.harikrishnarao.financetracker.ui.Format
import com.harikrishnarao.financetracker.ui.Notice
import com.harikrishnarao.financetracker.ui.RowsDivider
import com.harikrishnarao.financetracker.ui.ScreenTitle
import com.harikrishnarao.financetracker.ui.SectionLabel
import com.harikrishnarao.financetracker.ui.Tag
import com.harikrishnarao.financetracker.ui.theme.LocalFinanceColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The Family tab of Bills: shared bills, each member's share and who has paid this month. */
@Composable
fun FamilyContent(header: @Composable () -> Unit) {
    val vm: FamilyViewModel = viewModel(factory = AppViewModelFactory)
    val s by vm.state.collectAsStateWithLifecycle()
    var editingMember by remember { mutableStateOf<HouseholdMember?>(null) }
    var editingBill by remember { mutableStateOf<FamilyBillUi?>(null) }
    var newBill by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf<Pair<FamilyBillUi, MemberShare>?>(null) }
    var renaming by remember { mutableStateOf(false) }
    val fmt = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                ScreenTitle(
                    "Bills",
                    if (s.hasHousehold) "${s.householdName} · ${Format.money(s.pendingTotal)} pending in ${s.monthLabel}" else null,
                )
            }
            item { header() }

            if (s.loaded && !s.hasHousehold) {
                item { SetupCard(s.userName) { name, you -> vm.create(name, you) } }
                return@LazyColumn
            }
            if (!s.loaded) return@LazyColumn

            // ---- Members: share, paid, pending this month ----
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { SectionLabel("${s.householdName} · ${s.monthLabel}") }
                    TextButton(onClick = { renaming = true }) { Text("Rename") }
                }
            }
            item {
                Card {
                    s.members.forEachIndexed { i, m ->
                        if (i > 0) RowsDivider()
                        val t = s.totals[m.id]
                        Row(Modifier.fillMaxWidth().clickable { editingMember = m }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(m.name + if (m.isSelf) " (you)" else "", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (t == null || t.share == 0L) "No shared bills"
                                    else "Share ${Format.money(t.share)} · Paid ${Format.money(t.paid)} · Pending ${Format.money(t.pending)}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (t != null && t.share > 0) {
                                if (t.pending == 0L) Tag("All paid", LocalFinanceColors.current.okText)
                                else Text(Format.money(t.pending), style = MaterialTheme.typography.titleSmall, color = LocalFinanceColors.current.spending)
                            }
                        }
                    }
                    TextButton(onClick = { editingMember = HouseholdMember(name = "") }) { Text("+ Add member") }
                }
            }

            // ---- Shared bills ----
            item { SectionLabel("Shared bills") }
            if (s.bills.isEmpty()) {
                item { Notice("Add a bill the family shares, like streaming, rent or electricity, and choose how to split it.") }
            }
            s.bills.forEach { fb ->
                item(key = "fb${fb.bill.id}") {
                    Card {
                        Row(Modifier.fillMaxWidth().clickable { editingBill = fb }, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${fb.bill.name} · ${Format.money(fb.bill.amount)}", fontWeight = FontWeight.SemiBold)
                                Text(
                                    (if (fb.settled) "Settled for ${s.monthLabel} · next ${fb.nextDue.format(fmt)}" else "Due ${fb.nextDue.format(fmt)}") +
                                        " · ${fb.bill.splitRule.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (fb.settled) LocalFinanceColors.current.okText else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text("Edit", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        fb.shares.filter { it.share > 0 }.forEach { sh ->
                            RowsDivider()
                            Row(Modifier.fillMaxWidth().clickable { paying = fb to sh }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(s.name(sh.memberId), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(Format.money(sh.share), style = MaterialTheme.typography.bodyMedium)
                                Box(Modifier.width(10.dp))
                                StatusTag(sh)
                            }
                        }
                    }
                }
            }
            if (s.bills.isNotEmpty()) {
                item { Notice("Tap a person's row to mark what they paid. For now this lives on your phone; syncing to family phones comes in a later update.") }
            }
        }

        if (s.hasHousehold) {
            ExtendedFloatingActionButton(
                onClick = { newBill = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add shared bill") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            )
        }
    }

    editingMember?.let { m ->
        MemberDialog(m, onDismiss = { editingMember = null }, onSave = { vm.saveMember(it); editingMember = null },
            onDelete = { vm.deleteMember(m); editingMember = null })
    }
    if (newBill || editingBill != null) {
        val fb = editingBill
        SharedBillDialog(
            bill = fb?.bill,
            parts = fb?.parts.orEmpty(),
            members = s.members,
            onDismiss = { newBill = false; editingBill = null },
            onSave = { b, parts -> vm.saveBill(b, parts); newBill = false; editingBill = null },
            onDelete = { fb?.let { vm.deleteBill(it.bill.id) }; editingBill = null },
        )
    }
    paying?.let { (fb, sh) ->
        PaymentDialog(
            title = "${s.name(sh.memberId)} · ${fb.bill.name}",
            share = sh,
            onDismiss = { paying = null },
            onSave = { vm.setPaid(fb.bill.id, sh.memberId, it); paying = null },
        )
    }
    if (renaming) {
        var name by remember { mutableStateOf(s.householdName) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Household name") },
            text = { OutlinedTextField(name, { name = it.take(30) }, singleLine = true, label = { Text("e.g. Rao Home") }) },
            confirmButton = { TextButton(onClick = { vm.renameHousehold(name); renaming = false }, enabled = name.isNotBlank()) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun StatusTag(sh: MemberShare) {
    val fc = LocalFinanceColors.current
    when (sh.status) {
        ShareStatus.PAID -> Tag("Paid", fc.okText)
        ShareStatus.PARTIAL -> Tag("Partial · ${Format.money(sh.pending)} left", fc.warnText)
        ShareStatus.PENDING -> Tag("Pending", fc.spending, outlined = true)
    }
}

@Composable
private fun SetupCard(userName: String, onCreate: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var you by remember { mutableStateOf(userName) }
    Card {
        Text("Share bills with your family", style = MaterialTheme.typography.titleMedium)
        Text(
            "Add the bills you share (streaming, rent, electricity...), choose how to split them, and see who has paid each month. " +
                "You get a reminder before a due date while someone's share is pending.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(name, { name = it.take(30) }, label = { Text("Household name (e.g. Rao Home)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(you, { you = it.take(30) }, label = { Text("Your name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(onClick = { onCreate(name, you) }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Create household") }
        Text(
            "For now this stays on your phone and you mark who paid. Family members joining from their own phones comes in a later update.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MemberDialog(m: HouseholdMember, onDismiss: () -> Unit, onSave: (HouseholdMember) -> Unit, onDelete: () -> Unit) {
    var name by remember { mutableStateOf(m.name) }
    var confirm by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (m.id == 0L) "Add member" else "Edit member") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(30) }, label = { Text("Name") }, singleLine = true)
                if (m.id != 0L && !m.isSelf) {
                    TextButton(onClick = { if (confirm) onDelete() else confirm = true }) {
                        Text(if (confirm) "Tap again: removes them from every bill" else "Remove from family", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(m.copy(name = name)) }, enabled = name.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PaymentDialog(title: String, share: MemberShare, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var text by remember { mutableStateOf(if (share.paid > 0) Format.plainRupees(share.paid) else "") }
    val amount = Format.parseRupees(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Share this month: ${Format.money(share.share)}" + if (share.paid > 0) " · paid so far ${Format.money(share.paid)}" else "")
                Button(onClick = { onSave(share.share) }, modifier = Modifier.fillMaxWidth()) { Text("Paid in full") }
                OutlinedTextField(
                    text, { text = it.filter { c -> c.isDigit() || c == '.' }.take(10) },
                    label = { Text("Or amount paid so far (₹)") }, singleLine = true,
                    isError = text.isNotEmpty() && amount == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (share.paid > 0) {
                    OutlinedButton(onClick = { onSave(0) }, modifier = Modifier.fillMaxWidth()) { Text("Mark not paid") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { amount?.let(onSave) }, enabled = amount != null) { Text("Save amount") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SharedBillDialog(
    bill: SharedBill?,
    parts: List<SharedBillPart>,
    members: List<HouseholdMember>,
    onDismiss: () -> Unit,
    onSave: (SharedBill, List<SharedBillPart>) -> Unit,
    onDelete: () -> Unit,
) {
    val isNew = bill == null
    var name by remember { mutableStateOf(bill?.name.orEmpty()) }
    var amountText by remember { mutableStateOf(bill?.let { Format.plainRupees(it.amount) }.orEmpty()) }
    var dayText by remember { mutableStateOf((bill?.dueDay ?: LocalDate.now().dayOfMonth).toString()) }
    var rule by remember { mutableStateOf(bill?.splitRule ?: SplitRule.EQUAL) }
    var payer by remember { mutableStateOf(bill?.payerId ?: members.firstOrNull { it.isSelf }?.id) }
    var reminder by remember { mutableStateOf(bill?.reminderOn ?: true) }
    var confirmDelete by remember { mutableStateOf(false) }
    // Who takes part (new bill: everyone) and their typed amount or percentage.
    val included = remember { mutableStateMapOf<Long, Boolean>().apply { members.forEach { m -> put(m.id, isNew || parts.any { it.memberId == m.id }) } } }
    val values = remember {
        mutableStateMapOf<Long, String>().apply {
            parts.forEach { p ->
                put(p.memberId, when (bill?.splitRule) {
                    SplitRule.FIXED -> Format.plainRupees(p.value)
                    SplitRule.PERCENT -> Format.plainRupees(p.value) // basis points: 3333 -> "33.33"
                    else -> ""
                })
            }
        }
    }

    val amount = Format.parseRupees(amountText)
    val day = dayText.toIntOrNull()?.takeIf { it in 1..31 }
    val chosen = members.filter { included[it.id] == true }
    val splitParts = chosen.map { m ->
        val v = values[m.id].orEmpty()
        SplitPart(m.id, if (rule == SplitRule.FIXED || rule == SplitRule.PERCENT) Format.parseRupees(v) ?: 0L else 0L)
    }
    val problem = when {
        name.isBlank() -> "Enter a name."
        day == null -> "Due day must be 1 to 31."
        else -> Household.problem(amount ?: 0L, rule, splitParts, payer)
    }
    val preview = if (amount != null) Household.shares(amount, rule, splitParts, payer) else emptyMap()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add shared bill" else "Edit shared bill") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(30) }, label = { Text("Name (e.g. Streaming)") }, singleLine = true)
                OutlinedTextField(
                    amountText, { amountText = it.filter { c -> c.isDigit() || c == '.' }.take(10) },
                    label = { Text("Amount per month (₹)") }, singleLine = true, isError = amountText.isNotEmpty() && amount == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    dayText, { dayText = it.filter(Char::isDigit).take(2) },
                    label = { Text("Due day of month (1-31)") }, singleLine = true, isError = day == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Text("Split", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SplitRule.entries.forEach { r -> FilterChip(selected = rule == r, onClick = { rule = r }, label = { Text(r.label) }) }
                }
                Text("Who shares it", style = MaterialTheme.typography.labelLarge)
                members.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = included[m.id] == true, onCheckedChange = { included[m.id] = it })
                        Text(m.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (included[m.id] == true) {
                            when (rule) {
                                SplitRule.FIXED, SplitRule.PERCENT -> OutlinedTextField(
                                    values[m.id].orEmpty(), { values[m.id] = it.filter { c -> c.isDigit() || c == '.' }.take(9) },
                                    label = { Text(if (rule == SplitRule.FIXED) "₹" else "%") }, singleLine = true,
                                    modifier = Modifier.width(110.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                )
                                SplitRule.ONE_PAYS -> RadioButton(selected = payer == m.id, onClick = { payer = m.id })
                                SplitRule.EQUAL -> preview[m.id]?.let { Text(Format.money(it), style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                }
                if (problem != null) {
                    Text(problem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                } else if (rule != SplitRule.EQUAL) {
                    Text(
                        chosen.joinToString(" · ") { "${it.name} ${Format.money(preview[it.id] ?: 0)}" },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Remind before the due date", Modifier.weight(1f))
                    Switch(checked = reminder, onCheckedChange = { reminder = it })
                }
                if (!isNew) {
                    TextButton(onClick = { if (confirmDelete) onDelete() else confirmDelete = true }) {
                        Text(if (confirmDelete) "Tap again to delete" else "Delete bill", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = problem == null, onClick = {
                val b = (bill ?: SharedBill(name = "", amount = 0, dueDay = 1, splitRule = rule)).copy(
                    name = name, amount = amount!!, dueDay = day!!, splitRule = rule,
                    payerId = if (rule == SplitRule.ONE_PAYS) payer else null, reminderOn = reminder,
                )
                onSave(b, splitParts.map { SharedBillPart(b.id, it.memberId, it.value) })
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
