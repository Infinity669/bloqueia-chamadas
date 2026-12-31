package com.daniel.bloqueiachamadas

import android.telecom.Call
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.CallScreeningService

class BloqueioService : CallScreeningService() {
    override fun onScreenCall(callDetails: Call.Details) {
        val numero = callDetails.handle?.schemeSpecificPart ?: ""
        val prefs = getSharedPreferences("bloqueio", MODE_PRIVATE)
        val bloquearOcultos = prefs.getBoolean("ocultos", true)
        val lista = prefs.getStringSet("numeros", emptySet()) ?: emptySet()
        val limpo = numero.filter { it.isDigit() }
        val soContatos = prefs.getBoolean("so_contatos", false)
        val ehContato = limpo.isNotEmpty() && estaNosContatos(numero)
        val bloqueado = (bloquearOcultos && limpo.isEmpty()) ||
            (soContatos && !ehContato) ||
            (!ehContato && lista.any { limpo.endsWith(it.filter { c -> c.isDigit() }) })
        val resposta = CallResponse.Builder()
            .setDisallowCall(bloqueado)
            .setRejectCall(bloqueado)
            .setSkipCallLog(false)
            .setSkipNotification(bloqueado)
            .build()
        respondToCall(callDetails, resposta)
        if (bloqueado) {
            val historico = prefs.getStringSet("historico", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
            historico.add("${System.currentTimeMillis()}|$numero")
            prefs.edit().putStringSet("historico", historico).apply()
        }
    }

    private fun estaNosContatos(numero: String): Boolean {
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(numero))
            contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID),
                null, null, null)?.use { it.moveToFirst() } ?: false
        } catch (e: Exception) { false }
    }
}
