package com.upitracker.app.capture

import android.content.Context
import android.provider.Telephony
import com.upitracker.app.data.FinanceRepository
import com.upitracker.app.data.ServiceLocator
import com.upitracker.parser.SourceType
import com.upitracker.parser.TransactionParser

object SmsCapture {

    /** Bank and UPI SMS come from alphanumeric sender ids like "VM-SBIUPI", never from phone numbers. */
    fun looksLikeBankSender(sender: String?): Boolean {
        if (sender.isNullOrBlank()) return false
        val compact = sender.replace("+", "").replace(" ", "")
        return compact.any { it.isLetter() }
    }

    /** Key is the message body itself: bank SMS include a date and reference, so bodies are unique. */
    private fun keyFor(body: String) = "S|${body.trim().hashCode()}|${body.trim().length}"

    suspend fun process(context: Context, sender: String?, body: String, timestamp: Long): FinanceRepository.CaptureResult {
        if (!looksLikeBankSender(sender)) return FinanceRepository.CaptureResult.SKIPPED
        val parsed = TransactionParser.parse(body, sender) ?: return FinanceRepository.CaptureResult.SKIPPED
        return ServiceLocator.repository(context).recordCaptured(
            parsed = parsed,
            source = SourceType.SMS,
            sourceApp = "SMS ${sender.orEmpty()}",
            timestamp = timestamp,
            rawText = body,
            sourceKey = keyFor(body),
        )
    }

    data class ImportSummary(val added: Int, val merged: Int, val scanned: Int)

    /** Reads the SMS inbox for the last [days] days, oldest first so balances settle on the latest SMS. */
    suspend fun importHistory(context: Context, days: Int): ImportSummary =
        importSince(context, System.currentTimeMillis() - days * 24L * 60 * 60 * 1000)

    suspend fun importSince(context: Context, since: Long): ImportSummary {
        var added = 0
        var merged = 0
        var scanned = 0
        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            "${Telephony.Sms.DATE} >= ?",
            arrayOf(since.toString()),
            "${Telephony.Sms.DATE} ASC",
        )?.use { cursor ->
            val addressIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (cursor.moveToNext()) {
                scanned++
                val body = cursor.getString(bodyIdx) ?: continue
                when (process(context, cursor.getString(addressIdx), body, cursor.getLong(dateIdx))) {
                    FinanceRepository.CaptureResult.INSERTED -> added++
                    FinanceRepository.CaptureResult.MERGED -> merged++
                    FinanceRepository.CaptureResult.SKIPPED -> Unit
                }
            }
        }
        return ImportSummary(added, merged, scanned)
    }
}
