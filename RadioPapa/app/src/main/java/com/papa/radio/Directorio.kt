package com.papa.radio

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray

// Todas las radios de España según radio-browser.info (base de datos pública y colaborativa).
private val SERVIDORES = listOf("all", "de1", "de2")
private const val RUTA = "/json/stations/bycountrycodeexact/ES?hidebroken=true&order=clickcount&reverse=true"

private fun leer(json: String): List<Emisora> {
    val a = JSONArray(json)
    return (0 until a.length()).map { a.getJSONObject(it) }.mapNotNull { o ->
        val nombre = o.optString("name").trim()
        val url = o.optString("url_resolved").ifBlank { o.optString("url") }
        if (nombre.isEmpty() || !url.startsWith("http")) null
        else Emisora(nombre, url, o.optInt("hls") == 1, o.optString("favicon"))
    }.distinctBy { it.url }
}

// Lista guardada de la última descarga, para que aparezca al instante.
fun listaGuardada(f: File): List<Emisora> = runCatching { leer(f.readText()) }.getOrDefault(emptyList())

// Descarga la lista; devuelve null si ningún servidor responde. No llamar en el hilo principal.
fun descargarLista(f: File): List<Emisora>? {
    for (s in SERVIDORES) {
        try {
            val c = URL("https://$s.api.radio-browser.info$RUTA").openConnection() as HttpURLConnection
            c.connectTimeout = 10_000
            c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", "RadioPapa/1.1")
            val json = try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
            val lista = leer(json)
            if (lista.isNotEmpty()) {
                runCatching { f.writeText(json) }
                return lista
            }
        } catch (e: Exception) {
            // Probar el siguiente servidor
        }
    }
    return null
}
