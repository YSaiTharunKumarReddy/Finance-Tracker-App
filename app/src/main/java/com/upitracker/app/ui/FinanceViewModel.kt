package com.upitracker.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.upitracker.app.capture.SmsCapture
import com.upitracker.app.capture.SmsSync
import com.upitracker.app.capture.SmsSyncWorker
import com.upitracker.app.data.AccountEntity
import com.upitracker.app.data.AccountWithBalance
import com.upitracker.app.data.Prefs
import com.upitracker.app.data.ServiceLocator
import com.upitracker.app.data.TransactionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

class FinanceViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = ServiceLocator.repository(app)
    val prefs = Prefs(app)

    val accounts: StateFlow<List<AccountWithBalance>> =
        repo.observeAccounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val transactions: StateFlow<List<TransactionEntity>> =
        repo.observeTransactions().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun clearMessage() { _message.value = null }

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    /** Called whenever the app comes to the foreground: imports new bank SMS automatically. */
    fun autoSync() {
        viewModelScope.launch(Dispatchers.IO) {
            SmsSync.syncNew(getApplication(), "app-open")
            SmsSyncWorker.schedule(getApplication())
        }
    }

    suspend fun loadTransaction(id: Long): TransactionEntity? = repo.getTransaction(id)
    suspend fun loadAccount(id: Long): AccountEntity? = repo.getAccount(id)

    fun saveTransaction(t: TransactionEntity, rememberCategory: Boolean) = viewModelScope.launch {
        repo.saveTransaction(t, rememberCategory)
    }

    fun deleteTransaction(t: TransactionEntity) = viewModelScope.launch { repo.deleteTransaction(t) }

    fun markAllReviewed() = viewModelScope.launch { repo.markAllReviewed() }

    fun saveAccount(a: AccountEntity, currentBalancePaise: Long) = viewModelScope.launch {
        repo.saveAccount(a, currentBalancePaise)
    }

    fun deleteAccount(id: Long) = viewModelScope.launch { repo.deleteAccount(id) }

    fun importSms(days: Int) {
        if (_importing.value) return
        _importing.value = true
        viewModelScope.launch {
            try {
                val s = withContext(Dispatchers.IO) { SmsCapture.importHistory(getApplication(), days) }
                _message.value = "Checked ${s.scanned} SMS: ${s.added} new transactions, ${s.merged} matched to existing ones."
            } catch (e: SecurityException) {
                _message.value = "SMS permission is needed to import messages."
            } catch (e: Exception) {
                _message.value = "Import failed: ${e.message}"
            } finally {
                _importing.value = false
            }
        }
    }
}
