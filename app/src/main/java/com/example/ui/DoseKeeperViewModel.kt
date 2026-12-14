package com.example.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DoseKeeperApp
import com.example.data.AuthOutcome
import com.example.data.DoseKeeperRepository
import com.example.data.local.DoseLogEntity
import com.example.data.local.UserAccountEntity
import com.example.domain.DoseScheduleEngine
import com.example.domain.DoseSlot
import com.example.domain.DoseStatus
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.domain.FamilyProfile
import com.example.domain.HistoryRecord
import com.example.domain.LocalDay
import com.example.domain.MedicineForm
import com.example.domain.MedicineItem
import com.example.domain.NotificationItem
import com.example.domain.SafetyAlert
import com.example.domain.TimeOfDay
import com.example.domain.WeeklyDaySummary
import com.example.notifications.AlarmRingtone
import com.example.notifications.AlarmRingtoneStore
import com.example.notifications.AlarmSoundPlayer
import com.example.notifications.NotificationChannels
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AuthMode {
    LOGIN,
    SIGNUP,
    VERIFY,
    FORGOT,
    RESET,
}

@Immutable
data class AuthUiState(
    val mode: AuthMode = AuthMode.LOGIN,
    val pendingEmail: String = "",
    val offlineCodeHint: String? = null,
    val infoMessage: String? = null,
    val errorMessage: String? = null,
    val isSubmitting: Boolean = false,
)

@Immutable
data class DoseKeeperUiState(
    val isLoading: Boolean = true,
    val isAuthenticated: Boolean = false,
    val currentUser: UserAccountEntity? = null,
    val authState: AuthUiState = AuthUiState(),
    val today: LocalDay = LocalDay.today(),
    val nowTime: TimeOfDay = TimeOfDay.now(),
    val useRealClock: Boolean = true,
    val simulatedMinutes: Int = 9 * 60,
    val profiles: List<FamilyProfile> = emptyList(),
    val activeProfileId: String = "",
    val medicines: List<MedicineItem> = emptyList(),
    val doseLogs: Map<String, DoseStatus> = emptyMap(),
    val alerts: List<SafetyAlert> = emptyList(),
    val notifications: List<NotificationItem> = emptyList(),
    val notificationsRead: Boolean = false,
    val reminderSelectedDate: LocalDay = LocalDay.today(),
    val selectedRingtone: AlarmRingtone = AlarmRingtone.RINGTONE_1,
    val previewingRingtone: AlarmRingtone? = null,
    val activeAlarmSlot: DoseSlot? = null,
    val isAlarmRinging: Boolean = false,
) {
    val activeProfile: FamilyProfile?
        get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()

    val ownerProfile: FamilyProfile?
        get() = profiles.firstOrNull { it.isOwner } ?: profiles.firstOrNull()

    val unreadNotificationCount: Int
        get() = if (notificationsRead) 0 else notifications.size

    fun dosesFor(
        day: LocalDay,
        profileIdFilter: String? = null,
    ): List<DoseSlot> {
        val profileMap = profiles.associateBy { it.id }
        val slots = mutableListOf<DoseSlot>()
        for (med in medicines) {
            if (profileIdFilter != null && med.profileId != profileIdFilter) continue
            val prof = profileMap[med.profileId] ?: continue
            if (day.toEpochDay() < prof.createdAtEpochDay) continue
            if (!DoseScheduleEngine.isActiveOn(med, day)) continue
            for (timeStr in med.times) {
                val logId = DoseLogEntity.buildId(day.toEpochDay(), prof.id, med.id, timeStr)
                val logged = doseLogs[logId]
                val status = DoseScheduleEngine.computeDoseStatus(
                    scheduledTime = timeStr,
                    doseDay = day,
                    today = today,
                    nowTime = nowTime,
                    loggedStatus = logged,
                )
                slots.add(
                    DoseSlot(
                        profile = prof,
                        medicine = med,
                        scheduledTime = timeStr,
                        date = day,
                        status = status,
                    )
                )
            }
        }
        return slots.sortedBy { it.scheduledTime }
    }

    fun nextDoseSummaryFor(profileId: String): String {
        val todaySlots = dosesFor(today, profileId)
        val nextToday = todaySlots.firstOrNull { it.status == DoseStatus.DUE || it.status == DoseStatus.UPCOMING }
        if (nextToday != null) {
            return "${nextToday.medicine.name} · Today, ${TimeOfDay.fromHhMm(nextToday.scheduledTime).format12h()}"
        }
        val tomorrowSlots = dosesFor(today.plusDays(1), profileId)
        val firstTomorrow = tomorrowSlots.firstOrNull()
        return if (firstTomorrow != null) {
            "${firstTomorrow.medicine.name} · Tomorrow, ${TimeOfDay.fromHhMm(firstTomorrow.scheduledTime).format12h()}"
        } else {
            "No upcoming doses"
        }
    }

    fun weeklyHistoryFor(profileId: String): List<WeeklyDaySummary> {
        val list = mutableListOf<WeeklyDaySummary>()
        for (offset in 6 downTo 0) {
            val day = today.minusDays(offset)
            val slots = dosesFor(day, profileId)
            val taken = slots.count { it.status == DoseStatus.TAKEN }
            val skipped = slots.count { it.status == DoseStatus.SKIPPED }
            val missed = slots.count { it.status == DoseStatus.MISSED }
            list.add(
                WeeklyDaySummary(
                    day = day,
                    dayShort = day.dayOfWeekShort(),
                    taken = taken,
                    skipped = skipped,
                    missed = missed,
                    total = maxOf(1, slots.size),
                    isToday = offset == 0,
                )
            )
        }
        return list
    }

    fun historyFor(profileId: String, days: Int = 7): List<HistoryRecord> {
        val rows = mutableListOf<HistoryRecord>()
        for (back in 0 until days) {
            val day = today.minusDays(back)
            val slots = dosesFor(day, profileId)
            for (slot in slots) {
                if (slot.status == DoseStatus.TAKEN || slot.status == DoseStatus.SKIPPED || slot.status == DoseStatus.MISSED) {
                    rows.add(
                        HistoryRecord(
                            date = day,
                            scheduledTime = slot.scheduledTime,
                            medicineName = slot.medicine.name,
                            dose = slot.medicine.dose,
                            status = slot.status,
                        )
                    )
                }
            }
        }
        return rows.sortedByDescending { it.dateTimeSortKey() }
    }
}

private data class ClockSettings(
    val today: LocalDay = LocalDay.today(),
    val realTime: TimeOfDay = TimeOfDay.now(),
    val useRealClock: Boolean = true,
    val simulatedMinutes: Int = 9 * 60,
) {
    val effectiveTime: TimeOfDay
        get() = if (useRealClock) realTime else TimeOfDay.fromMinutes(simulatedMinutes)
}

class DoseKeeperViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository: DoseKeeperRepository = (application as DoseKeeperApp).repository

    private val clockSettings = MutableStateFlow(ClockSettings())
    private val activeProfileId = MutableStateFlow("")
    private val notificationsRead = MutableStateFlow(false)
    private val reminderSelectedDate = MutableStateFlow(LocalDay.today())
    private val sessionInitialized = MutableStateFlow(false)
    private val authState = MutableStateFlow(AuthUiState())
    private val selectedRingtone = MutableStateFlow(AlarmRingtoneStore.getSelected(appContext))
    private val activeAlarmSlot = MutableStateFlow<DoseSlot?>(null)
    private val activeAlarmNotificationId = MutableStateFlow<Int?>(null)
    private val dismissedAlarmKeys = MutableStateFlow<Set<String>>(emptySet())

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.verifySavedSession()
            sessionInitialized.value = true
            if (repository.currentUserId() != null) {
                rescheduleAlarmsInternal()
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                clockSettings.value = clockSettings.value.copy(
                    today = LocalDay.today(),
                    realTime = TimeOfDay.now(),
                )
            }
        }
    }

    private val metaFlow = combine(
        activeProfileId,
        notificationsRead,
        reminderSelectedDate,
        sessionInitialized,
        authState,
    ) { a, n, d, initDone, auth ->
        MetaState(a, n, d, initDone, auth)
    }

    private val alarmMetaFlow = combine(
        selectedRingtone,
        AlarmSoundPlayer.previewingRingtone,
        activeAlarmSlot,
        AlarmSoundPlayer.isAlarmRinging,
    ) { ringtone, previewing, activeSlot, ringing ->
        AlarmMetaState(
            selectedRingtone = ringtone,
            previewingRingtone = previewing,
            activeAlarmSlot = activeSlot,
            isAlarmRinging = ringing,
        )
    }

    private val baseDataFlow = combine(
        repository.currentUserFlow,
        repository.profilesFlow,
        repository.medicinesFlow,
        repository.doseLogsFlow,
    ) { user, profiles, medicines, logs ->
        RepoSnapshot(user, profiles, medicines, logs)
    }

    val uiState: StateFlow<DoseKeeperUiState> = combine(
        baseDataFlow,
        clockSettings,
        metaFlow,
        alarmMetaFlow,
    ) { repo, clock, meta, alarmMeta ->
        val currentUser = repo.currentUser
        val profiles = repo.profiles
        val medicines = repo.medicines
        val logs = repo.doseLogs
        val isAuthenticated = currentUser != null
        val effectiveProfileId = profiles.firstOrNull { it.id == meta.activeProfileId }?.id
            ?: profiles.firstOrNull { it.isOwner }?.id
            ?: profiles.firstOrNull()?.id.orEmpty()

        val alerts = if (isAuthenticated) {
            DoseScheduleEngine.buildAlerts(profiles, medicines, clock.today)
        } else {
            emptyList()
        }

        val profileMap = profiles.associateBy { it.id }
        val todayAllDoses = if (isAuthenticated) {
            medicines.flatMap { med ->
                val prof = profileMap[med.profileId] ?: return@flatMap emptyList()
                if (!DoseScheduleEngine.isActiveOn(med, clock.today)) return@flatMap emptyList()
                med.times.map { timeStr ->
                    val logId = DoseLogEntity.buildId(clock.today.toEpochDay(), prof.id, med.id, timeStr)
                    val status = DoseScheduleEngine.computeDoseStatus(
                        scheduledTime = timeStr,
                        doseDay = clock.today,
                        today = clock.today,
                        nowTime = clock.effectiveTime,
                        loggedStatus = logs[logId],
                    )
                    DoseSlot(prof, med, timeStr, clock.today, status)
                }
            }.sortedBy { it.scheduledTime }
        } else {
            emptyList()
        }

        val notifications = if (isAuthenticated) {
            DoseScheduleEngine.buildNotifications(
                todayDoses = todayAllDoses,
                alerts = alerts,
                nowTime = clock.effectiveTime,
            )
        } else {
            emptyList()
        }

        DoseKeeperUiState(
            isLoading = !meta.sessionInitialized,
            isAuthenticated = isAuthenticated,
            currentUser = currentUser,
            authState = meta.authState,
            today = clock.today,
            nowTime = clock.effectiveTime,
            useRealClock = clock.useRealClock,
            simulatedMinutes = clock.simulatedMinutes,
            profiles = profiles,
            activeProfileId = effectiveProfileId,
            medicines = medicines,
            doseLogs = logs,
            alerts = alerts,
            notifications = notifications,
            notificationsRead = meta.notificationsRead,
            reminderSelectedDate = meta.reminderDate,
            selectedRingtone = alarmMeta.selectedRingtone,
            previewingRingtone = alarmMeta.previewingRingtone,
            activeAlarmSlot = alarmMeta.activeAlarmSlot,
            isAlarmRinging = alarmMeta.isAlarmRinging,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DoseKeeperUiState(),
    )

    init {
        viewModelScope.launch {
            uiState.collect { state ->
                if (!state.isAuthenticated) return@collect
                val active = activeAlarmSlot.value
                if (active != null && active.medicine.id != TEST_ALARM_MED_ID) {
                    val logId = DoseLogEntity.buildId(
                        active.date.toEpochDay(),
                        active.profile.id,
                        active.medicine.id,
                        active.scheduledTime,
                    )
                    if (state.doseLogs[logId] != null) {
                        AlarmSoundPlayer.stop()
                        activeAlarmSlot.value = null
                        activeAlarmNotificationId.value = null
                    }
                    return@collect
                }
                if (active == null) {
                    val nowMin = state.nowTime.toMinutes()
                    val candidate = state.dosesFor(state.today).firstOrNull { slot ->
                        val schedMin = TimeOfDay.fromHhMm(slot.scheduledTime).toMinutes()
                        slot.medicine.remindersEnabled &&
                            slot.status == DoseStatus.DUE &&
                            nowMin in schedMin..(schedMin + DoseScheduleEngine.GRACE_MINUTES) &&
                            alarmSlotKey(slot) !in dismissedAlarmKeys.value
                    }
                    if (candidate != null) {
                        activeAlarmSlot.value = candidate
                        AlarmSoundPlayer.startAlarm(appContext, selectedRingtone.value)
                    }
                }
            }
        }
    }

    // --- Authentication actions ---
    fun setAuthMode(mode: AuthMode) {
        authState.value = authState.value.copy(
            mode = mode,
            errorMessage = null,
            infoMessage = if (mode == AuthMode.LOGIN || mode == AuthMode.SIGNUP) null else authState.value.infoMessage,
            offlineCodeHint = if (mode == AuthMode.LOGIN || mode == AuthMode.SIGNUP || mode == AuthMode.FORGOT) null else authState.value.offlineCodeHint,
        )
    }

    fun submitLogin(email: String, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            authState.value = authState.value.copy(isSubmitting = true, errorMessage = null, infoMessage = null)
            when (val res = repository.login(email, password)) {
                is AuthOutcome.SignedIn -> {
                    activeProfileId.value = ""
                    authState.value = AuthUiState()
                    rescheduleAlarmsInternal()
                    res.message?.let { _toastEvents.tryEmit(it) }
                }
                is AuthOutcome.NeedsVerification -> {
                    authState.value = AuthUiState(
                        mode = AuthMode.VERIFY,
                        pendingEmail = res.email,
                        offlineCodeHint = res.offlineCode,
                        infoMessage = res.message,
                    )
                }
                is AuthOutcome.Error -> {
                    authState.value = authState.value.copy(isSubmitting = false, errorMessage = res.message)
                }
                else -> authState.value = authState.value.copy(isSubmitting = false)
            }
        }
    }

    fun submitSignUp(
        fullName: String,
        email: String,
        phone: String,
        password: String,
        confirmPassword: String,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            authState.value = authState.value.copy(isSubmitting = true, errorMessage = null, infoMessage = null)
            when (val res = repository.signUp(fullName, email, phone, password, confirmPassword)) {
                is AuthOutcome.NeedsVerification -> {
                    authState.value = AuthUiState(
                        mode = AuthMode.VERIFY,
                        pendingEmail = res.email,
                        offlineCodeHint = res.offlineCode,
                        infoMessage = res.message,
                    )
                }
                is AuthOutcome.Error -> {
                    authState.value = authState.value.copy(isSubmitting = false, errorMessage = res.message)
                }
                else -> authState.value = authState.value.copy(isSubmitting = false)
            }
        }
    }

    fun submitVerifyCode(code: String) {
        val email = authState.value.pendingEmail
        viewModelScope.launch(Dispatchers.IO) {
            authState.value = authState.value.copy(isSubmitting = true, errorMessage = null)
            when (val res = repository.verifyEmailCode(email, code)) {
                is AuthOutcome.SignedIn -> {
                    activeProfileId.value = ""
                    authState.value = AuthUiState()
                    rescheduleAlarmsInternal()
                    res.message?.let { _toastEvents.tryEmit(it) }
                }
                is AuthOutcome.Error -> {
                    authState.value = authState.value.copy(isSubmitting = false, errorMessage = res.message)
                }
                else -> authState.value = authState.value.copy(isSubmitting = false)
            }
        }
    }

    fun submitForgotPassword(email: String) {
        viewModelScope.launch(Dispatchers.IO) {
            authState.value = authState.value.copy(isSubmitting = true, errorMessage = null, infoMessage = null)
            when (val res = repository.requestPasswordReset(email)) {
                is AuthOutcome.ResetCodeIssued -> {
                    authState.value = AuthUiState(
                        mode = AuthMode.RESET,
                        pendingEmail = res.email,
                        offlineCodeHint = res.offlineCode,
                        infoMessage = res.message,
                    )
                }
                is AuthOutcome.Error -> {
                    authState.value = authState.value.copy(isSubmitting = false, errorMessage = res.message)
                }
                else -> authState.value = authState.value.copy(isSubmitting = false)
            }
        }
    }

    fun submitResetPassword(code: String, newPassword: String, confirmPassword: String) {
        val email = authState.value.pendingEmail
        viewModelScope.launch(Dispatchers.IO) {
            authState.value = authState.value.copy(isSubmitting = true, errorMessage = null)
            when (val res = repository.completePasswordReset(email, code, newPassword, confirmPassword)) {
                is AuthOutcome.PasswordResetDone -> {
                    authState.value = AuthUiState(
                        mode = AuthMode.LOGIN,
                        infoMessage = res.message,
                    )
                }
                is AuthOutcome.Error -> {
                    authState.value = authState.value.copy(isSubmitting = false, errorMessage = res.message)
                }
                else -> authState.value = authState.value.copy(isSubmitting = false)
            }
        }
    }

    fun resendAuthCode(purpose: String) {
        val email = authState.value.pendingEmail
        viewModelScope.launch(Dispatchers.IO) {
            when (val res = repository.resendCode(email, purpose)) {
                is AuthOutcome.NeedsVerification -> {
                    authState.value = authState.value.copy(
                        offlineCodeHint = res.offlineCode,
                        infoMessage = res.message,
                        errorMessage = null,
                    )
                }
                is AuthOutcome.ResetCodeIssued -> {
                    authState.value = authState.value.copy(
                        offlineCodeHint = res.offlineCode,
                        infoMessage = res.message,
                        errorMessage = null,
                    )
                }
                is AuthOutcome.Error -> {
                    authState.value = authState.value.copy(errorMessage = res.message)
                }
                else -> Unit
            }
        }
    }

    fun startDemoAccount() {
        viewModelScope.launch(Dispatchers.IO) {
            authState.value = authState.value.copy(isSubmitting = true, errorMessage = null)
            repository.startDemoAccount()
            activeProfileId.value = ""
            authState.value = AuthUiState()
            rescheduleAlarmsInternal()
            _toastEvents.tryEmit("Signed into Demo Account.")
        }
    }

    fun logout() {
        viewModelScope.launch(Dispatchers.IO) {
            AlarmSoundPlayer.stop()
            activeAlarmSlot.value = null
            activeAlarmNotificationId.value = null
            dismissedAlarmKeys.value = emptySet()
            val meds = repository.getAllMedicinesOnce()
            meds.forEach { ReminderScheduler.cancelAlarmsForMedicine(appContext, it) }
            repository.logout()
            activeProfileId.value = ""
            authState.value = AuthUiState(mode = AuthMode.LOGIN)
        }
    }

    // --- Main App Actions ---
    fun selectActiveProfile(profileId: String) {
        activeProfileId.value = profileId
    }

    fun setReminderDate(day: LocalDay) {
        reminderSelectedDate.value = day
    }

    fun markNotificationsRead() {
        notificationsRead.value = true
    }

    fun setUseRealClock(useReal: Boolean) {
        clockSettings.value = clockSettings.value.copy(
            useRealClock = useReal,
            realTime = TimeOfDay.now(),
            today = LocalDay.today(),
        )
    }

    fun setSimulatedMinutes(minutes: Int) {
        clockSettings.value = clockSettings.value.copy(
            useRealClock = false,
            simulatedMinutes = minutes.coerceIn(0, 23 * 60 + 45),
        )
    }

    fun setDoseStatus(
        day: LocalDay,
        profileId: String,
        medicineId: String,
        scheduledTime: String,
        newStatus: DoseStatus?,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setDoseStatus(day, profileId, medicineId, scheduledTime, newStatus)
            notificationsRead.value = false
        }
    }

    fun saveMedicine(
        medicine: MedicineItem,
        originalProfileId: String? = null,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val saved = repository.saveMedicine(medicine, originalProfileId)
            rescheduleAlarmsInternal()
            val profName = uiState.value.profiles.firstOrNull { it.id == saved.profileId }?.shortName ?: ""
            _toastEvents.tryEmit(
                if (profName.isNotEmpty()) "Saved ${saved.name} for $profName." else "Saved ${saved.name}."
            )
        }
    }

    fun deleteMedicine(medicine: MedicineItem) {
        viewModelScope.launch(Dispatchers.IO) {
            ReminderScheduler.cancelAlarmsForMedicine(appContext, medicine)
            repository.deleteMedicine(medicine.id)
            rescheduleAlarmsInternal()
            _toastEvents.tryEmit("Deleted ${medicine.name}.")
        }
    }

    fun updateStock(medicineId: String, newStock: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateMedicineStock(medicineId, newStock)
            _toastEvents.tryEmit("Stock quantity updated.")
        }
    }

    fun addFamilyMember(
        fullName: String,
        relation: String,
        age: Int,
        sex: String,
        conditions: String,
        allergies: String,
        phone: String,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val created = repository.addFamilyMember(
                fullName = fullName,
                relation = relation,
                age = age,
                sex = sex,
                conditions = conditions,
                allergies = allergies,
                contactPhone = phone,
            )
            _toastEvents.tryEmit("Added ${created.fullName} to your family.")
        }
    }

    fun updateProfile(profile: FamilyProfile) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateProfile(profile)
            rescheduleAlarmsInternal()
            _toastEvents.tryEmit("Profile updated.")
        }
    }

    fun deleteProfile(profile: FamilyProfile) {
        if (profile.isOwner) return
        viewModelScope.launch(Dispatchers.IO) {
            val meds = repository.getAllMedicinesOnce().filter { it.profileId == profile.id }
            meds.forEach { ReminderScheduler.cancelAlarmsForMedicine(appContext, it) }
            repository.deleteProfile(profile.id)
            if (activeProfileId.value == profile.id) {
                activeProfileId.value = uiState.value.ownerProfile?.id.orEmpty()
            }
            rescheduleAlarmsInternal()
            _toastEvents.tryEmit("Deleted profile for ${profile.shortName}.")
        }
    }

    // --- Alarm & Ringtone Actions ---
    fun selectRingtone(ringtone: AlarmRingtone) {
        AlarmRingtoneStore.setSelected(appContext, ringtone)
        selectedRingtone.value = ringtone
        NotificationChannels.ensureCreated(appContext)
        _toastEvents.tryEmit("Alarm ringtone set to ${ringtone.title}.")
    }

    fun togglePreviewRingtone(ringtone: AlarmRingtone) {
        AlarmSoundPlayer.togglePreview(appContext, ringtone)
    }

    fun stopRingtonePreview() {
        if (AlarmSoundPlayer.previewingRingtone.value != null) {
            AlarmSoundPlayer.stop()
        }
    }

    fun triggerTestAlarm() {
        val state = uiState.value
        val activeProf = state.activeProfile
        val candidate = state.dosesFor(state.today, activeProf?.id)
            .firstOrNull { it.status == DoseStatus.DUE || it.status == DoseStatus.UPCOMING }
            ?: state.dosesFor(state.today)
                .firstOrNull { it.status == DoseStatus.DUE || it.status == DoseStatus.UPCOMING }
            ?: state.dosesFor(state.today).firstOrNull()
            ?: buildFallbackSampleSlot(activeProf, state.today, state.nowTime)

        activeAlarmNotificationId.value = null
        activeAlarmSlot.value = candidate
        AlarmSoundPlayer.startAlarm(appContext, selectedRingtone.value)
    }

    fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) return
        if (!intent.getBooleanExtra(ReminderScheduler.EXTRA_OPEN_ALARM_POPUP, false)) return
        val state = uiState.value
        if (!state.isAuthenticated) return

        val profileId = intent.getStringExtra(ReminderScheduler.EXTRA_PROFILE_ID) ?: return
        val medicineId = intent.getStringExtra(ReminderScheduler.EXTRA_MEDICINE_ID) ?: return
        val timeStr = intent.getStringExtra(ReminderScheduler.EXTRA_TIME_STR) ?: return
        val dayEpoch = intent.getLongExtra(ReminderScheduler.EXTRA_DAY_EPOCH, state.today.toEpochDay())
        val notifId = intent.getIntExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, -1)

        val profile = state.profiles.firstOrNull { it.id == profileId } ?: return
        val medicine = state.medicines.firstOrNull { it.id == medicineId } ?: return
        val logId = DoseLogEntity.buildId(dayEpoch, profileId, medicineId, timeStr)
        if (state.doseLogs[logId] != null) return

        val day = LocalDay.fromEpochDay(dayEpoch)
        val slot = DoseSlot(
            profile = profile,
            medicine = medicine,
            scheduledTime = timeStr,
            date = day,
            status = DoseStatus.DUE,
        )
        activeAlarmNotificationId.value = notifId.takeIf { it != -1 }
        activeAlarmSlot.value = slot
        if (!AlarmSoundPlayer.isAlarmRinging.value) {
            AlarmSoundPlayer.startAlarm(appContext, selectedRingtone.value)
        }
    }

    fun markActiveAlarmTaken() {
        val slot = activeAlarmSlot.value ?: return
        stopAndClearActiveAlarm(slot)
        if (slot.medicine.id != TEST_ALARM_MED_ID) {
            setDoseStatus(slot.date, slot.profile.id, slot.medicine.id, slot.scheduledTime, DoseStatus.TAKEN)
            _toastEvents.tryEmit("Marked ${slot.medicine.name} as taken.")
        } else {
            _toastEvents.tryEmit("Sample alarm marked as taken.")
        }
    }

    fun skipActiveAlarm() {
        val slot = activeAlarmSlot.value ?: return
        stopAndClearActiveAlarm(slot)
        if (slot.medicine.id != TEST_ALARM_MED_ID) {
            setDoseStatus(slot.date, slot.profile.id, slot.medicine.id, slot.scheduledTime, DoseStatus.SKIPPED)
            _toastEvents.tryEmit("Skipped ${slot.medicine.name}.")
        } else {
            _toastEvents.tryEmit("Sample alarm skipped.")
        }
    }

    fun dismissActiveAlarm() {
        val slot = activeAlarmSlot.value ?: return
        stopAndClearActiveAlarm(slot)
    }

    private fun stopAndClearActiveAlarm(slot: DoseSlot) {
        AlarmSoundPlayer.stop()
        activeAlarmNotificationId.value?.let { notifId ->
            NotificationManagerCompat.from(appContext).cancel(notifId)
        }
        activeAlarmNotificationId.value = null
        dismissedAlarmKeys.value = dismissedAlarmKeys.value + alarmSlotKey(slot)
        activeAlarmSlot.value = null
    }

    private fun alarmSlotKey(slot: DoseSlot): String =
        "${slot.date.toEpochDay()}|${slot.profile.id}|${slot.medicine.id}|${slot.scheduledTime}"

    private fun buildFallbackSampleSlot(
        activeProfile: FamilyProfile?,
        today: LocalDay,
        nowTime: TimeOfDay,
    ): DoseSlot {
        val profile = activeProfile ?: FamilyProfile(
            id = "sample_profile",
            shortName = "You",
            fullName = "Caregiver",
            relation = "Self",
            age = 35,
            sex = "Other",
            conditions = "",
            allergies = "",
            contactName = "",
            contactPhone = "",
            isOwner = true,
            sortOrder = 0,
            createdAtEpochDay = today.toEpochDay(),
        )
        val med = MedicineItem(
            id = TEST_ALARM_MED_ID,
            profileId = profile.id,
            name = "Vitamin D3",
            dose = "1,000 IU",
            form = MedicineForm.CAPSULE,
            times = listOf(nowTime.toHhMm()),
            stock = 20,
            total = 30,
            expiryDay = today.plusDays(180),
            startDay = today,
            endDay = null,
            paused = false,
            remindersEnabled = true,
            instructions = "Take with water",
        )
        return DoseSlot(
            profile = profile,
            medicine = med,
            scheduledTime = nowTime.toHhMm(),
            date = today,
            status = DoseStatus.DUE,
        )
    }

    fun copyPickedPhoto(uri: android.net.Uri): String? =
        repository.copyPickedPhotoToAppStorage(appContext, uri)

    fun rescheduleAlarms() {
        viewModelScope.launch(Dispatchers.IO) {
            rescheduleAlarmsInternal()
        }
    }

    private suspend fun rescheduleAlarmsInternal() {
        val profiles = repository.getAllProfilesOnce().associate { it.id to it.shortName }
        val medicines = repository.getAllMedicinesOnce()
        ReminderScheduler.rescheduleAll(appContext, medicines, profiles)
    }

    private data class MetaState(
        val activeProfileId: String,
        val notificationsRead: Boolean,
        val reminderDate: LocalDay,
        val sessionInitialized: Boolean,
        val authState: AuthUiState,
    )

    private data class AlarmMetaState(
        val selectedRingtone: AlarmRingtone,
        val previewingRingtone: AlarmRingtone?,
        val activeAlarmSlot: DoseSlot?,
        val isAlarmRinging: Boolean,
    )

    private data class RepoSnapshot(
        val currentUser: UserAccountEntity?,
        val profiles: List<FamilyProfile>,
        val medicines: List<MedicineItem>,
        val doseLogs: Map<String, DoseStatus>,
    )

    companion object {
        private const val TEST_ALARM_MED_ID = "__test_alarm_medicine__"
    }
}
