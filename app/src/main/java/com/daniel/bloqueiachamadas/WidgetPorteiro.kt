package com.daniel.bloqueiachamadas

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Widget da tela inicial: estado da portaria e barradas de hoje. */
class WidgetPorteiro : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { atualizarUm(ctx, manager, it) }
    }

    companion object {
        fun atualizarTodos(ctx: Context) {
            try {
                val manager = AppWidgetManager.getInstance(ctx)
                val ids = manager.getAppWidgetIds(
                    ComponentName(ctx, WidgetPorteiro::class.java))
                ids.forEach { atualizarUm(ctx, manager, it) }
            } catch (e: Exception) { }
        }

        private fun atualizarUm(ctx: Context, manager: AppWidgetManager, id: Int) {
            val prefs = ctx.getSharedPreferences("bloqueio", Context.MODE_PRIVATE)
            val agora = System.currentTimeMillis()
            val hist = prefs.getStringSet("historico", emptySet()) ?: emptySet()
            val hoje = hist.count {
                val t = it.substringBefore("|").toLongOrNull() ?: 0L
                agora - t < 24 * 60 * 60 * 1000L
            }
            val estado = when {
                prefs.getBoolean("panico", false) -> "BLOQUEIO TOTAL"
                agora < prefs.getLong("liberado_ate", 0L) -> "PORTEIRA ABERTA"
                agora < prefs.getLong("foco_ate", 0L) -> "MODO FOCO"
                else -> "DE PLANTÃO"
            }
            // sem classe R na compilação manual: ids resolvidos por nome
            fun id(nome: String, tipo: String) =
                ctx.resources.getIdentifier(nome, tipo, ctx.packageName)
            val views = RemoteViews(ctx.packageName, id("widget_porteiro", "layout"))
            views.setTextViewText(id("widget_estado", "id"), estado)
            views.setTextViewText(id("widget_numero", "id"), hoje.toString())
            views.setTextViewText(id("widget_rotulo", "id"),
                if (hoje == 1) "barrada hoje" else "barradas hoje")
            val abrir = PendingIntent.getActivity(ctx, 0,
                Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(id("widget_raiz", "id"), abrir)
            manager.updateAppWidget(id, views)
        }
    }
}
