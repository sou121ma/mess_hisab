package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.entity.ExportedPdf
import com.example.data.local.entity.MarketExpense
import com.example.data.local.entity.MealEntryWithParticipants
import com.example.data.local.entity.MealPeriod
import com.example.data.local.entity.TeamMember
import com.example.data.local.entity.UserProfile
import com.example.data.repository.MemberHistoryCheck
import com.example.data.repository.MessRepository
import com.example.data.repository.OperationResult
import com.example.domain.FinancialCalculator
import com.example.domain.PeriodFinancialSummary
import android.content.Context
import com.example.service.BackupRestoreService
import com.example.service.BackupValidationResult
import com.example.service.GoogleAuthHelper
import com.example.service.ParsedBackup
import com.example.service.PdfExportService
import com.example.service.StorageManagerService
import com.example.service.StorageStats
import com.example.service.WebSyncRepository
import com.example.util.FileShareUtils
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal

sealed class ProfileState {
    data object Loading : ProfileState()
    data object NeedsSetup : ProfileState()
    data class Ready(val profile: UserProfile) : ProfileState()
}

sealed class WebUploadStatus {
    data object Idle : WebUploadStatus()
    data object Uploading : WebUploadStatus()
    data class Success(val uploadedAt: Long) : WebUploadStatus()
    data class Failed(val errorDetail: String? = null) : WebUploadStatus()
}

data class DashboardUiState(
    val profile: UserProfile? = null,
    val allMembers: List<TeamMember> = emptyList(),
    val activeMembers: List<TeamMember> = emptyList(),
    val periods: List<MealPeriod> = emptyList(),
    val activePeriod: MealPeriod? = null,
    val summary: PeriodFinancialSummary = FinancialCalculator.calculatePeriodSummary(null, emptyList(), emptyList(), emptyList()),
    val periodSummaries: Map<Long, PeriodFinancialSummary> = emptyMap(),
    val isRefreshing: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    val repository = MessRepository(db)
    private val pdfService = PdfExportService(application)
    private val backupService = BackupRestoreService(db)
    private val storageService = StorageManagerService(application)
    private val webSyncRepository by lazy { WebSyncRepository(application) }

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _selectedPeriodId = MutableStateFlow<Long?>(null)
    val selectedPeriodId: StateFlow<Long?> = _selectedPeriodId.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)

    private val _storageStats = MutableStateFlow(storageService.calculateStorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _pendingRestoreBackup = MutableStateFlow<ParsedBackup?>(null)
    val pendingRestoreBackup: StateFlow<ParsedBackup?> = _pendingRestoreBackup.asStateFlow()

    private val _isExportingPdf = MutableStateFlow(false)
    val isExportingPdf: StateFlow<Boolean> = _isExportingPdf.asStateFlow()

    private val _webUploadStatus = MutableStateFlow<WebUploadStatus>(WebUploadStatus.Idle)
    val webUploadStatus: StateFlow<WebUploadStatus> = _webUploadStatus.asStateFlow()

    private val _isSigningInGoogle = MutableStateFlow(false)
    val isSigningInGoogle: StateFlow<Boolean> = _isSigningInGoogle.asStateFlow()

    val googleUser: StateFlow<FirebaseUser?> = GoogleAuthHelper.observeAuthState(application)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = GoogleAuthHelper.currentUserOrNull(application)
        )

    val profileState: StateFlow<ProfileState> = repository.userProfile
        .combine(MutableStateFlow(true)) { profile, _ ->
            if (profile == null) ProfileState.NeedsSetup else ProfileState.Ready(profile)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfileState.Loading)

    val allMembers: StateFlow<List<TeamMember>> = repository.allMembers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeMembers: StateFlow<List<TeamMember>> = repository.activeMembers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPeriods: StateFlow<List<MealPeriod>> = repository.allPeriods
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allExportedPdfs: StateFlow<List<ExportedPdf>> = repository.allExportedPdfs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allExpenses: StateFlow<List<MarketExpense>> = repository.allExpenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMeals: StateFlow<List<MealEntryWithParticipants>> = repository.allMeals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dashboardState: StateFlow<DashboardUiState> = combine(
        repository.userProfile,
        repository.allMembers,
        repository.allPeriods,
        repository.allExpenses,
        repository.allMeals,
        repository.appSettings,
        _selectedPeriodId,
        _isRefreshing
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val profile = values[0] as UserProfile?
        @Suppress("UNCHECKED_CAST")
        val members = values[1] as List<TeamMember>
        @Suppress("UNCHECKED_CAST")
        val periods = values[2] as List<MealPeriod>
        @Suppress("UNCHECKED_CAST")
        val expenses = values[3] as List<MarketExpense>
        @Suppress("UNCHECKED_CAST")
        val meals = values[4] as List<MealEntryWithParticipants>
        val settings = values[5] as com.example.data.local.entity.AppSettings?
        val manualPeriodId = values[6] as Long?
        val refreshing = values[7] as Boolean

        val effectivePeriodId = manualPeriodId ?: settings?.lastSelectedPeriodId
        val activePeriod = periods.firstOrNull { it.id == effectivePeriodId } ?: periods.firstOrNull()

        val expensesByPeriod = expenses.groupBy { it.periodId }
        val mealsByPeriod = meals.groupBy { it.entry.periodId }

        val summariesMap = periods.associate { period ->
            period.id to FinancialCalculator.calculatePeriodSummary(
                period = period,
                allMembers = members,
                expenses = expensesByPeriod[period.id].orEmpty(),
                meals = mealsByPeriod[period.id].orEmpty()
            )
        }

        val currentSummary = if (activePeriod != null) {
            summariesMap[activePeriod.id]!!
        } else {
            FinancialCalculator.calculatePeriodSummary(
                period = null,
                allMembers = members,
                expenses = emptyList(),
                meals = emptyList()
            )
        }

        DashboardUiState(
            profile = profile,
            allMembers = members,
            activeMembers = members.filter { it.isActive },
            periods = periods,
            activePeriod = activePeriod,
            summary = currentSummary,
            periodSummaries = summariesMap,
            isRefreshing = refreshing
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    fun selectPeriod(periodId: Long) {
        _selectedPeriodId.value = periodId
        viewModelScope.launch {
            repository.setSelectedPeriodId(periodId)
        }
    }

    fun triggerRefresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            refreshStorageStats()
            kotlinx.coroutines.delay(250)
            _isRefreshing.value = false
        }
    }

    fun saveProfile(name: String, mobile: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = repository.saveUserProfile(name, mobile)) {
                is OperationResult.Success -> {
                    _toastEvents.tryEmit("Profile সংরক্ষিত হয়েছে")
                    onSuccess()
                }
                is OperationResult.Error -> _toastEvents.tryEmit(res.message)
            }
        }
    }

    fun saveNewMembers(entries: List<Pair<String, BigDecimal>>, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = repository.addMembers(entries)) {
                is OperationResult.Success -> {
                    _toastEvents.tryEmit("${res.data.size} জন সদস্য যোগ করা হয়েছে")
                    onSuccess()
                }
                is OperationResult.Error -> _toastEvents.tryEmit(res.message)
            }
        }
    }

    fun updateMember(member: TeamMember, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = repository.updateMember(member)) {
                is OperationResult.Success -> {
                    _toastEvents.tryEmit("সদস্যের তথ্য আপডেট হয়েছে")
                    onSuccess()
                }
                is OperationResult.Error -> _toastEvents.tryEmit(res.message)
            }
        }
    }

    suspend fun getMemberHistory(memberId: Long): MemberHistoryCheck {
        return repository.checkMemberHistory(memberId)
    }

    fun deleteOrDeactivateMember(member: TeamMember) {
        viewModelScope.launch {
            when (val res = repository.deleteOrDeactivateMember(member)) {
                is OperationResult.Success -> _toastEvents.tryEmit(res.data)
                is OperationResult.Error -> _toastEvents.tryEmit(res.message)
            }
        }
    }

    fun reactivateMember(member: TeamMember) {
        viewModelScope.launch {
            repository.reactivateMember(member)
            _toastEvents.tryEmit("${member.name} আবার সক্রিয় করা হয়েছে")
        }
    }

    suspend fun suggestNextPeriodDates(): Pair<Long, Long> = repository.suggestNextPeriodDates()

    fun createPeriod(name: String, startUtc: Long, endUtc: Long, onResult: (OperationResult<Long>) -> Unit) {
        viewModelScope.launch {
            val res = repository.createPeriod(name, startUtc, endUtc)
            if (res is OperationResult.Success) {
                _selectedPeriodId.value = res.data
                _toastEvents.tryEmit("নতুন Period তৈরি হয়েছে")
            }
            onResult(res)
        }
    }

    fun updatePeriod(period: MealPeriod, onResult: (OperationResult<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = repository.updatePeriod(period)
            if (res is OperationResult.Success) {
                _toastEvents.tryEmit("Period আপডেট হয়েছে")
            }
            onResult(res)
        }
    }

    fun deletePeriod(period: MealPeriod) {
        viewModelScope.launch {
            repository.deletePeriod(period)
            refreshStorageStats()
            _toastEvents.tryEmit("Period মুছে ফেলা হয়েছে")
        }
    }

    fun saveMarketExpense(
        expenseId: Long = 0L,
        periodId: Long,
        description: String,
        amount: BigDecimal,
        paidByMemberId: Long,
        dateUtc: Long,
        notes: String,
        onResult: (OperationResult<Long>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.saveMarketExpense(expenseId, periodId, description, amount, paidByMemberId, dateUtc, notes)
            if (res is OperationResult.Success) {
                _toastEvents.tryEmit(if (expenseId == 0L) "বাজার যোগ করা হয়েছে" else "বাজার আপডেট হয়েছে")
            }
            onResult(res)
        }
    }

    fun deleteMarketExpense(expense: MarketExpense) {
        viewModelScope.launch {
            repository.deleteMarketExpense(expense)
            _toastEvents.tryEmit("বাজারের হিসাব মুছে ফেলা হয়েছে")
        }
    }

    fun saveDailyMeals(
        periodId: Long,
        dateUtc: Long,
        lunchMemberIds: List<Long>,
        dinnerMemberIds: List<Long>,
        onResult: (OperationResult<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.saveDailyMeals(periodId, dateUtc, lunchMemberIds, dinnerMemberIds)
            if (res is OperationResult.Success) {
                _toastEvents.tryEmit("দৈনিক মিল সংরক্ষিত হয়েছে")
            }
            onResult(res)
        }
    }

    fun deleteMealsForDate(periodId: Long, dateUtc: Long) {
        viewModelScope.launch {
            repository.deleteMealsForDate(periodId, dateUtc)
            _toastEvents.tryEmit("ঐ দিনের মিল মুছে ফেলা হয়েছে")
        }
    }

    fun exportPdfForPeriod(
        periodId: Long,
        includeMarketDetails: Boolean,
        onExported: (ExportedPdf) -> Unit
    ) {
        viewModelScope.launch {
            _isExportingPdf.value = true
            try {
                val exported = withContext(Dispatchers.IO) {
                    val (period, expenses, meals) = repository.getPeriodSnapshot(periodId)
                    if (period == null) return@withContext null
                    val members = repository.getAllMembersOnce()
                    val summary = FinancialCalculator.calculatePeriodSummary(period, members, expenses, meals)
                    val pdf = pdfService.generatePeriodReport(
                        period = period,
                        summary = summary,
                        expenses = expenses,
                        membersMap = members.associateBy { it.id },
                        includeMarketDetails = includeMarketDetails
                    )
                    val id = repository.recordExportedPdf(pdf)
                    pdf.copy(id = id)
                }
                if (exported != null) {
                    refreshStorageStats()
                    _toastEvents.tryEmit("PDF তৈরি হয়েছে: ${exported.fileName}")
                    onExported(exported)
                } else {
                    _toastEvents.tryEmit("Period পাওয়া যায়নি")
                }
            } catch (e: Exception) {
                _toastEvents.tryEmit("PDF তৈরিতে ত্রুটি হয়েছে: ${e.localizedMessage ?: "Error"}")
            } finally {
                _isExportingPdf.value = false
            }
        }
    }

    fun deleteExportedPdf(pdf: ExportedPdf) {
        viewModelScope.launch {
            repository.deleteExportedPdf(pdf)
            refreshStorageStats()
            _toastEvents.tryEmit("PDF মুছে ফেলা হয়েছে")
        }
    }

    fun saveBackupToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) { backupService.exportBackupJson() }
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Output stream unavailable")
                }
                refreshStorageStats()
                _toastEvents.tryEmit("Backup JSON আপনার নির্বাচিত ফোল্ডারে সেভ হয়েছে!")
            } catch (e: Exception) {
                _toastEvents.tryEmit("Backup সেভ করতে সমস্যা হয়েছে: ${e.localizedMessage}")
            }
        }
    }

    fun exportAndShareBackup(activityContext: android.content.Context) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) { backupService.exportBackupJson() }
                FileShareUtils.shareBackupFile(activityContext, json)
                refreshStorageStats()
            } catch (e: Exception) {
                _toastEvents.tryEmit("Backup ব্যর্থ হয়েছে: ${e.localizedMessage}")
            }
        }
    }

    fun inspectBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val content = getApplication<Application>().contentResolver
                        .openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: return@withContext BackupValidationResult.Invalid("ফাইলটি পড়া যায়নি")
                    backupService.validateBackupJson(content)
                } catch (e: Exception) {
                    BackupValidationResult.Invalid("ফাইল পড়তে ত্রুটি: ${e.localizedMessage}")
                }
            }
            when (result) {
                is BackupValidationResult.Valid -> _pendingRestoreBackup.value = result.backup
                is BackupValidationResult.Invalid -> _toastEvents.tryEmit(result.errorMessage)
            }
        }
    }

    fun dismissPendingRestore() {
        _pendingRestoreBackup.value = null
    }

    fun confirmRestoreBackup() {
        val parsed = _pendingRestoreBackup.value ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    backupService.restoreBackup(parsed)
                }
                _pendingRestoreBackup.value = null
                _selectedPeriodId.value = parsed.appSettings?.lastSelectedPeriodId
                refreshStorageStats()
                _toastEvents.tryEmit("সমস্ত ডেটা সফলভাবে Restore হয়েছে")
            } catch (e: Exception) {
                _toastEvents.tryEmit("Restore করতে সমস্যা হয়েছে: ${e.localizedMessage}")
            }
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch(Dispatchers.IO) {
            _storageStats.value = storageService.calculateStorageStats()
        }
    }

    fun clearSafeCache() {
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) { storageService.clearSafeCache() }
            refreshStorageStats()
            _toastEvents.tryEmit("Cache পরিষ্কার করা হয়েছে (${com.example.util.MoneyUtils.formatBytes(freed)} মুক্ত হয়েছে)")
        }
    }

    fun attemptSilentGoogleSignIn(activityContext: Context) {
        viewModelScope.launch {
            GoogleAuthHelper.attemptAutoSignIn(activityContext)
        }
    }

    fun signInWithGoogle(
        activityContext: Context,
        uploadAfterSignIn: Boolean = false,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (_isSigningInGoogle.value) return
        viewModelScope.launch {
            _isSigningInGoogle.value = true
            val result = GoogleAuthHelper.onGoogleSignInClicked(activityContext)
            _isSigningInGoogle.value = false
            result.onSuccess {
                _toastEvents.tryEmit("Google অ্যাকাউন্ট সংযুক্ত হয়েছে")
                onComplete(true)
                if (uploadAfterSignIn) {
                    uploadBackupToWeb()
                }
            }.onFailure { err ->
                if (err !is androidx.credentials.exceptions.GetCredentialCancellationException) {
                    val detail = err.localizedMessage?.takeIf { it.isNotBlank() }?.take(120)
                    val msg = if (detail != null) {
                        "Google Sign-In ব্যর্থ হয়েছে: $detail"
                    } else {
                        "Google Sign-In ব্যর্থ হয়েছে"
                    }
                    _toastEvents.tryEmit(msg)
                }
                onComplete(false)
            }
        }
    }

    fun signOutGoogle(activityContext: Context) {
        viewModelScope.launch {
            GoogleAuthHelper.signOut(activityContext)
            _webUploadStatus.value = WebUploadStatus.Idle
            _toastEvents.tryEmit("Google অ্যাকাউন্ট Sign Out করা হয়েছে")
        }
    }

    fun uploadBackupToWeb() {
        if (_webUploadStatus.value is WebUploadStatus.Uploading) return
        viewModelScope.launch {
            _webUploadStatus.value = WebUploadStatus.Uploading
            val jsonContent = try {
                withContext(Dispatchers.IO) {
                    backupService.exportBackupJson()
                }
            } catch (e: Exception) {
                _webUploadStatus.value = WebUploadStatus.Failed(e.localizedMessage)
                _toastEvents.tryEmit("Upload Failed – Please Try Again")
                return@launch
            }

            val uploadResult = withContext(Dispatchers.IO) {
                webSyncRepository.uploadLatestBackupJson(jsonContent)
            }

            uploadResult.onSuccess { timestamp ->
                _webUploadStatus.value = WebUploadStatus.Success(timestamp)
                _toastEvents.tryEmit("Successfully Updated to Web")
            }.onFailure { err ->
                _webUploadStatus.value = WebUploadStatus.Failed(err.localizedMessage)
                _toastEvents.tryEmit("Upload Failed – Please Try Again")
            }
        }
    }
}
