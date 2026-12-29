package com.stillmind.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stillmind.app.domain.CoachCheckInSettings
import com.stillmind.app.domain.DigestSettings
import com.stillmind.app.domain.FilterSettings
import com.stillmind.app.domain.QuietHoursCodec
import com.stillmind.app.domain.QuietHoursLogic
import com.stillmind.app.domain.QuietHoursSettings
import com.stillmind.app.domain.QuietHoursWindow
import com.stillmind.app.domain.ReminderSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "stillmind_settings")

class SettingsStore(private val context: Context) {
    private val filterEnabled = booleanPreferencesKey("filter_enabled")
    private val scheduleEnabled = booleanPreferencesKey("schedule_enabled")
    private val startMinutes = intPreferencesKey("schedule_start_minutes")
    private val endMinutes = intPreferencesKey("schedule_end_minutes")
    private val noisyPackages = stringSetPreferencesKey("noisy_packages")

    private val remindersEnabled = booleanPreferencesKey("reminders_enabled")
    private val morningHour = intPreferencesKey("morning_hour")
    private val morningMinute = intPreferencesKey("morning_minute")
    private val eveningHour = intPreferencesKey("evening_hour")
    private val eveningMinute = intPreferencesKey("evening_minute")
    private val digestHour = intPreferencesKey("digest_hour")
    private val digestMinute = intPreferencesKey("digest_minute")
    private val digestEnabled = booleanPreferencesKey("digest_enabled")
    private val quietHoursEnabled = booleanPreferencesKey("quiet_hours_enabled")
    private val quietHoursAllowWhitelisted = booleanPreferencesKey("quiet_hours_allow_whitelisted")
    private val quietHoursWindows = stringPreferencesKey("quiet_hours_windows")
    private val coachCheckInEnabled = booleanPreferencesKey("coach_checkin_enabled")
    private val coachCheckInHour = intPreferencesKey("coach_checkin_hour")
    private val coachCheckInMinute = intPreferencesKey("coach_checkin_minute")

    val filterSettings: Flow<FilterSettings> = context.settingsDataStore.data.map { prefs ->
        FilterSettings(
            enabled = prefs[filterEnabled] ?: false,
            scheduleEnabled = prefs[scheduleEnabled] ?: false,
            startMinutes = prefs[startMinutes] ?: (9 * 60),
            endMinutes = prefs[endMinutes] ?: (18 * 60),
            noisyPackages = prefs[noisyPackages] ?: emptySet(),
        )
    }

    val reminderSettings: Flow<ReminderSettings> = context.settingsDataStore.data.map { prefs ->
        ReminderSettings(
            enabled = prefs[remindersEnabled] ?: true,
            morningHour = prefs[morningHour] ?: 8,
            morningMinute = prefs[morningMinute] ?: 30,
            eveningHour = prefs[eveningHour] ?: 21,
            eveningMinute = prefs[eveningMinute] ?: 0,
            digestHour = prefs[digestHour] ?: 18,
            digestMinute = prefs[digestMinute] ?: 0,
        )
    }

    val digestSettings: Flow<DigestSettings> = context.settingsDataStore.data.map { prefs ->
        DigestSettings(
            enabled = prefs[digestEnabled] ?: false,
            hour = prefs[digestHour] ?: 18,
            minute = prefs[digestMinute] ?: 0,
        )
    }

    val quietHoursSettings: Flow<QuietHoursSettings> = context.settingsDataStore.data.map { prefs ->
        QuietHoursSettings(
            enabled = prefs[quietHoursEnabled] ?: false,
            allowWhitelistedApps = prefs[quietHoursAllowWhitelisted] ?: true,
            windows = QuietHoursCodec.decode(prefs[quietHoursWindows]),
        )
    }

    val coachCheckInSettings: Flow<CoachCheckInSettings> = context.settingsDataStore.data.map { prefs ->
        CoachCheckInSettings(
            enabled = prefs[coachCheckInEnabled] ?: false,
            hour = prefs[coachCheckInHour] ?: 20,
            minute = prefs[coachCheckInMinute] ?: 30,
        )
    }

    suspend fun currentFilter(): FilterSettings = filterSettings.first()

    suspend fun currentReminders(): ReminderSettings = reminderSettings.first()

    suspend fun currentDigest(): DigestSettings = digestSettings.first()

    suspend fun currentQuietHours(): QuietHoursSettings = quietHoursSettings.first()

    suspend fun currentCoachCheckIn(): CoachCheckInSettings = coachCheckInSettings.first()

    suspend fun setFilterEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[filterEnabled] = enabled }
    }

    suspend fun setScheduleEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[scheduleEnabled] = enabled }
    }

    suspend fun setSchedule(start: Int, end: Int) {
        context.settingsDataStore.edit {
            it[startMinutes] = start
            it[endMinutes] = end
        }
    }

    suspend fun setNoisyPackages(packages: Set<String>) {
        context.settingsDataStore.edit { it[noisyPackages] = packages }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[remindersEnabled] = enabled }
    }

    suspend fun setMorningTime(hour: Int, minute: Int) {
        context.settingsDataStore.edit {
            it[morningHour] = hour
            it[morningMinute] = minute
        }
    }

    suspend fun setEveningTime(hour: Int, minute: Int) {
        context.settingsDataStore.edit {
            it[eveningHour] = hour
            it[eveningMinute] = minute
        }
    }

    suspend fun setDigestTime(hour: Int, minute: Int) {
        context.settingsDataStore.edit {
            it[digestHour] = hour.coerceIn(0, 23)
            it[digestMinute] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setDigestEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[digestEnabled] = enabled }
    }

    suspend fun setQuietHoursEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[quietHoursEnabled] = enabled
            if (prefs[quietHoursWindows] == null) {
                prefs[quietHoursWindows] = QuietHoursCodec.encode(QuietHoursLogic.defaultWindows())
            }
        }
    }

    suspend fun setQuietHoursAllowWhitelistedApps(allow: Boolean) {
        context.settingsDataStore.edit { it[quietHoursAllowWhitelisted] = allow }
    }

    suspend fun setQuietHoursWindows(windows: List<QuietHoursWindow>) {
        context.settingsDataStore.edit {
            it[quietHoursWindows] = QuietHoursCodec.encode(windows.map(QuietHoursLogic::sanitizeWindow))
        }
    }

    suspend fun setCoachCheckInEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[coachCheckInEnabled] = enabled }
    }

    suspend fun setCoachCheckInTime(hour: Int, minute: Int) {
        context.settingsDataStore.edit {
            it[coachCheckInHour] = hour.coerceIn(0, 23)
            it[coachCheckInMinute] = minute.coerceIn(0, 59)
        }
    }
}
