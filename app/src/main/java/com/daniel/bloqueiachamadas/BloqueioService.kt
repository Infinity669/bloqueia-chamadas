package com.daniel.bloqueiachamadas

import android.telecom.Call
import android.telecom.CallScreeningService

class BloqueioService : CallScreeningService() {
    override fun onScreenCall(callDetails: Call.Details) {
        val numero = callDetails.handle?.schemeSpecificPart ?: ""
        val prefs = getSharedPreferences("bloqueio", MODE_PRIVATE)
        val bloquearOcultos = prefs.getBoolean("ocultos", true)
        val lista = prefs.getStringSet("numeros", emptySet()) ?: emptySet()
        val limpo = numero.filter { it.isDigit() }
        val bloqueado = (bloquearOcultos && limpo.isEmpty()) ||
            lista.any { limpo.endsWith(it.filter { c -> c.isDigit() }) }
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
}
