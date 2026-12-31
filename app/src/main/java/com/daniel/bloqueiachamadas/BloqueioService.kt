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
        val repetidas = prefs.getBoolean("repetidas", true)
        val agora = System.currentTimeMillis()
        val ultimoNumero = prefs.getString("ultimo_numero", "")
        val ultimoQuando = prefs.getLong("ultimo_quando", 0L)
        val segundaVez = repetidas && limpo.isNotEmpty() &&
            limpo == ultimoNumero && agora - ultimoQuando < 5 * 60 * 1000L
        if (limpo.isNotEmpty()) prefs.edit()
            .putString("ultimo_numero", limpo).putLong("ultimo_quando", agora).apply()
        val prefixos = prefs.getStringSet("prefixos", setOf("0800", "0300")) ?: emptySet()
        val sem55 = limpo.removePrefix("55")
        val prefixoBarrado = prefixos.any { sem55.startsWith(it) }
        val focoAte = prefs.getLong("foco_ate", 0L)
        val emFoco = agora < focoAte
        val vip = (prefs.getStringSet("vip", emptySet()) ?: emptySet())
            .any { limpo.endsWith(it.filter { c -> c.isDigit() }) }
        val hora = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val noite = prefs.getBoolean("silencio_noite", false) && (hora >= 22 || hora < 7)
        val panico = prefs.getBoolean("panico", false)
        val tentativas = prefs.getInt("tentativas_$limpo", 0) + 1
        if (limpo.isNotEmpty() && !ehContato)
            prefs.edit().putInt("tentativas_$limpo", tentativas).apply()
        val insistente = tentativas >= 9
        val liberadoAte = prefs.getLong("liberado_ate", 0L)
        val porteiraAberta = agora < liberadoAte
        val naLista = !ehContato && lista.any { limpo.endsWith(it.filter { c -> c.isDigit() }) }
        val motivo = when {
            bloquearOcultos && limpo.isEmpty() -> "oculto"
            prefixoBarrado -> "prefixo"
            panico && !ehContato -> "panico"
            emFoco && !ehContato -> "foco"
            noite && !ehContato -> "noite"
            insistente -> "insistente"
            soContatos && !ehContato -> "so_contatos"
            naLista -> "lista"
            else -> ""
        }
        val bloqueado = !porteiraAberta && !vip && !segundaVez && motivo.isNotEmpty()
        val resposta = CallResponse.Builder()
            .setDisallowCall(bloqueado)
            .setRejectCall(bloqueado)
            .setSkipCallLog(false)
            .setSkipNotification(bloqueado)
            .build()
        respondToCall(callDetails, resposta)
        if (bloqueado) {
            val historico = prefs.getStringSet("historico", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
            historico.add("${System.currentTimeMillis()}|$numero|$motivo")
            prefs.edit().putStringSet("historico", historico).apply()
            notificar(numero, motivo)
            WidgetPorteiro.atualizarTodos(this)
        }
    }

    private fun notificar(numero: String, motivo: String) {
        try {
            val canal = "porteiro"
            val nm = getSystemService(android.app.NotificationManager::class.java)
            nm.createNotificationChannel(android.app.NotificationChannel(
                canal, "Porteiro de Chamadas",
                android.app.NotificationManager.IMPORTANCE_DEFAULT))
            val n = android.app.Notification.Builder(this, canal)
                .setSmallIcon(android.R.drawable.stat_sys_phone_call)
                .setContentTitle("Chamada barrada")
                .setContentText(when {
                    numero.isEmpty() -> "Número oculto não passou pela portaria."
                    motivo == "prefixo" -> "$numero, prefixo de spam, não passou."
                    motivo == "so_contatos" -> "$numero não está nos contatos e caiu."
                    else -> "$numero não passou pela portaria."
                })
                .setAutoCancel(true).build()
            nm.notify(System.currentTimeMillis().toInt(), n)
        } catch (e: Exception) { }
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
