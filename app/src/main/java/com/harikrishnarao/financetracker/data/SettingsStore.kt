package com.harikrishnarao.financetracker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.harikrishnarao.financetracker.domain.PayCycleConfig
import com.harikrishnarao.financetracker.domain.PayRule
import java.time.LocalDate

/** Calm presets: quiet greys with one soft accent, each in a light and a dark version. */
enum class AppTheme(val label: String, val description: String) {
    SLATE("Slate", "Soft blue-grey"),
    SAGE("Sage", "Muted green"),
    SAND("Sand", "Warm beige"),
    PLUM("Plum", "Dusty violet"),
    MONO("Mono", "Black, white and grey only");

    companion object {
        /** Older versions had bright themes; each maps to its closest calm preset. */
        fun fromStored(name: String?): AppTheme = when (name) {
            "COBALT" -> SLATE
            "CRIMSON" -> SAND
            "NEBULA" -> PLUM
            else -> entries.firstOrNull { it.name == name } ?: SLATE
        }
    }
}

/** Light, dark, or whatever the phone is set to. */
enum class ThemeMode(val label: String) { SYSTEM("Follow phone"), LIGHT("Light"), DARK("Dark") }

data class Settings(
    val theme: AppTheme = AppTheme.SLATE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val userName: String = "",
    /** Name printed on your bank accounts, used to spot transfers to your own accounts. */
    val bankName: String = "",
    val onboardingDone: Boolean = false,
    val smsEnabled: Boolean = false,
    val parserVersion: Int = 0,
    /** Last [com.harikrishnarao.financetracker.sms.Categorizer.VERSION] used to re-sort old items. */
    val sortVersion: Int = 0,
    val checklistDismissed: Boolean = false,
    val lastSyncAt: Long = 0,
    val lastSmsTimestamp: Long = 0,
    val lastSyncRead: Long = 0,
    val lastSyncAdded: Long = 0,
    /** e.g. "2 OTPs, 1 promo, 1 duplicate". */
    val lastSyncSkipped: String = "",
    val incomeOverride: Long = 0,
    val payCycle: PayCycleConfig = PayCycleConfig(),
    /** Family (household) name, e.g. "Rao Home". Blank = no household yet. */
    val householdName: String = "",
)

private val Context.dataStore by preferencesDataStore(name = "settings")

/** App settings. Takes the DataStore so tests can give it a temporary file. */
class SettingsStore(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.dataStore)

    private object K {
        val theme = stringPreferencesKey("theme")
        val themeMode = stringPreferencesKey("theme_mode")
        val name = stringPreferencesKey("user_name")
        val bankName = stringPreferencesKey("bank_account_name")
        val onboarding = booleanPreferencesKey("onboarding_done")
        val smsEnabled = booleanPreferencesKey("sms_enabled")
        val parserVersion = intPreferencesKey("parser_version")
        val sortVersion = intPreferencesKey("sort_version")
        val checklistDismissed = booleanPreferencesKey("checklist_dismissed")
        val lastSyncAt = longPreferencesKey("last_sync_at")
        val lastSmsTs = longPreferencesKey("last_sms_ts")
        val read = longPreferencesKey("last_sync_read")
        val added = longPreferencesKey("last_sync_added")
        val skipped = stringPreferencesKey("last_sync_skipped_text")
        val income = longPreferencesKey("income_override")
        val payRule = stringPreferencesKey("pay_rule")
        val payDay = intPreferencesKey("pay_fixed_day")
        val payActual = longPreferencesKey("pay_actual_epoch_day")
        val household = stringPreferencesKey("household_name")
    }

    val settings: Flow<Settings> = store.data.map { p -> p.toSettings() }

    suspend fun current(): Settings = settings.first()

    private fun Preferences.toSettings() = Settings(
        theme = AppTheme.fromStored(this[K.theme]),
        themeMode = ThemeMode.entries.firstOrNull { it.name == this[K.themeMode] } ?: ThemeMode.SYSTEM,
        userName = this[K.name] ?: "",
        bankName = this[K.bankName] ?: "",
        onboardingDone = this[K.onboarding] ?: false,
        smsEnabled = this[K.smsEnabled] ?: false,
        parserVersion = this[K.parserVersion] ?: 0,
        sortVersion = this[K.sortVersion] ?: 0,
        checklistDismissed = this[K.checklistDismissed] ?: false,
        lastSyncAt = this[K.lastSyncAt] ?: 0,
        lastSmsTimestamp = this[K.lastSmsTs] ?: 0,
        lastSyncRead = this[K.read] ?: 0,
        lastSyncAdded = this[K.added] ?: 0,
        lastSyncSkipped = this[K.skipped] ?: "",
        incomeOverride = this[K.income] ?: 0,
        payCycle = PayCycleConfig(
            rule = PayRule.entries.firstOrNull { it.name == this[K.payRule] } ?: PayRule.NONE,
            fixedDay = this[K.payDay] ?: 1,
            actualPayday = this[K.payActual]?.takeIf { it > 0 }?.let(LocalDate::ofEpochDay),
        ),
        householdName = this[K.household] ?: "",
    )

    suspend fun setTheme(theme: AppTheme) = store.edit { it[K.theme] = theme.name }
    suspend fun setThemeMode(mode: ThemeMode) = store.edit { it[K.themeMode] = mode.name }
    suspend fun setHouseholdName(name: String) = store.edit { it[K.household] = name }
    suspend fun setUserName(name: String) = store.edit { it[K.name] = name.trim().take(30) }
    suspend fun setBankName(name: String) = store.edit { it[K.bankName] = name.trim().take(60) }
    suspend fun setOnboardingDone(smsEnabled: Boolean) = store.edit {
        it[K.onboarding] = true
        it[K.smsEnabled] = smsEnabled
    }
    suspend fun setSmsEnabled(on: Boolean) = store.edit { it[K.smsEnabled] = on }
    suspend fun setParserVersion(v: Int) = store.edit { it[K.parserVersion] = v }
    suspend fun setSortVersion(v: Int) = store.edit { it[K.sortVersion] = v }
    suspend fun setChecklistDismissed(on: Boolean) = store.edit { it[K.checklistDismissed] = on }
    suspend fun setIncomeOverride(paise: Long) = store.edit { it[K.income] = paise }
    suspend fun setPayRule(rule: PayRule, fixedDay: Int) = store.edit {
        it[K.payRule] = rule.name
        it[K.payDay] = fixedDay.coerceIn(1, 31)
    }
    /** Salary came on [day] instead of the rule's date; null clears the correction. */
    suspend fun setActualPayday(day: LocalDate?) = store.edit { it[K.payActual] = day?.toEpochDay() ?: 0L }
    suspend fun resetSmsCursor() = store.edit { it[K.lastSmsTs] = 0 }

    suspend fun recordSync(at: Long, lastSmsTs: Long, read: Int, added: Int, skipped: String) = store.edit {
        it[K.lastSyncAt] = at
        it[K.lastSmsTs] = lastSmsTs
        it[K.read] = read.toLong()
        it[K.added] = added.toLong()
        it[K.skipped] = skipped
    }
}
