// Radio Papá. GPL-3.0. Based on SimpMusic by maxrave-dev
// https://github.com/maxrave-dev/SimpMusic
package com.papa.radio

import android.content.ComponentName
import android.os.Bundle
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Image
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.saveable.rememberSaveable
import coil.compose.AsyncImage
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

// Color base (seed) de SimpMusic
private val Acento = Color(0xFFFFB7A0)
private val Fondo = Color(0xFF23111F)
private val Crema = Color.White
private val Degradado = Brush.horizontalGradient(listOf(Color(0xFFFF7A45), Color(0xFFC93B6B)))
private val Paletas = listOf(
    listOf(Color(0xFFC0492B), Color(0xFF6E2417)),
    listOf(Color(0xFF2E6F73), Color(0xFF17383D)),
    listOf(Color(0xFFB7791F), Color(0xFF6B420E)),
    listOf(Color(0xFF6B7F3A), Color(0xFF36431B)),
    listOf(Color(0xFF8E3B46), Color(0xFF481A24)),
    listOf(Color(0xFF3F5C8C), Color(0xFF1F2D4A)),
)

class MainActivity : ComponentActivity() {
    private var futuro: ListenableFuture<MediaController>? = null
    private var radio by mutableStateOf<MediaController?>(null)
    private var ultima by mutableStateOf<Emisora?>(null)
    private var actual by mutableStateOf("")
    private var estado by mutableStateOf("Toca una radio")

    private var nombre by mutableStateOf("")
    private var favs by mutableStateOf(emptySet<String>())
    private val prefs by lazy { getSharedPreferences("perfil", MODE_PRIVATE) }

    private fun marcar(e: Emisora) {
        favs = if (e.url in favs) favs - e.url else favs + e.url
        prefs.edit().putStringSet("favs", favs).apply()
    }

    private var grande by mutableStateOf(false)

    private fun abrir(e: Emisora) {
        ultima = e
        if (actual != e.url) tocar(e)
        grande = true
    }

    // Pasa a la radio anterior o siguiente de su misma lista.
    private fun saltar(paso: Int) {
        val e = ultima ?: return
        val lista = listOf(ESPANA, CHILE, todas).firstOrNull { l -> l.any { it.url == e.url } } ?: return
        val i = lista.indexOfFirst { it.url == e.url }
        abrir(lista[(i + paso + lista.size) % lista.size])
    }

    private var todas by mutableStateOf(emptyList<Emisora>())
    private var busqueda by mutableStateOf("")
    private var aviso by mutableStateOf("Cargando radios…")
    private var cargando = false

    private fun cargar() {
        if (cargando) return
        cargando = true
        aviso = "Cargando radios…"
        val archivo = java.io.File(filesDir, "espana.json")
        kotlin.concurrent.thread {
            // Lista incluida en la app: funciona aunque el directorio no responda.
            val fijas = runCatching {
                assets.open("espana.tsv").bufferedReader().useLines { lineas ->
                    lineas.map { it.split("\t") }.filter { it.size == 4 }
                        .map { Emisora(it[0], it[1], it[2] == "1", it[3]) }.toList()
                }
            }.getOrDefault(emptyList())
            val guardada = listaGuardada(archivo)
            runOnUiThread { todas = (fijas + guardada).distinctBy { it.url } }
            val nueva = descargarLista(archivo)
            runOnUiThread {
                if (nueva != null) todas = (fijas + nueva).distinctBy { it.url }
                aviso = if (nueva == null && guardada.isEmpty()) "Faltan radios por descargar. Toca para reintentar." else ""
                cargando = false
            }
        }
    }

    private val escucha = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = actualizar(player)
        override fun onPlayerError(error: PlaybackException) {
            estado = "No se pudo conectar. Toca otra vez."
        }
    }

    private fun actualizar(p: Player) {
        val activa = p.playbackState != Player.STATE_IDLE && p.playWhenReady
        actual = if (activa) p.currentMediaItem?.mediaId ?: "" else ""
        p.currentMediaItem?.let { item ->
            ultima = (ESPANA + CHILE + todas).find { it.url == item.mediaId }
                ?: Emisora(
                    item.mediaMetadata.title?.toString() ?: "Radio", item.mediaId,
                    item.mediaMetadata.extras?.getBoolean("hls") == true,
                    item.mediaMetadata.artworkUri?.toString() ?: ""
                )
        }
        estado = when {
            p.playerError != null -> "No se pudo conectar. Toca otra vez."
            !activa -> "Toca una radio"
            p.playbackState == Player.STATE_BUFFERING -> "Conectando…"
            else -> "Sonando: ${p.mediaMetadata.title ?: ""}"
        }
    }

    private fun tocar(e: Emisora) {
        val p = radio ?: return
        if (actual == e.url) { p.stop(); return }
        val datos = MediaMetadata.Builder().setTitle(e.nombre)
            .setArtworkUri(e.logo.takeIf { it.isNotBlank() }?.let { android.net.Uri.parse(it) })
            .setExtras(Bundle().apply { putBoolean("hls", e.hls) }).build()
        p.setMediaItem(MediaItem.Builder().setMediaId(e.url).setMediaMetadata(datos).build())
        p.prepare()
        p.play()
    }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, RadioService::class.java))
        val f = MediaController.Builder(this, token).buildAsync()
        futuro = f
        f.addListener({
            if (!f.isCancelled) {
                radio = f.get().also { it.addListener(escucha); actualizar(it) }
            }
        }, androidx.core.content.ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        radio?.removeListener(escucha)
        radio = null
        futuro?.let { MediaController.releaseFuture(it) }
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cargar()
        nombre = prefs.getString("nombre", "") ?: ""
        favs = prefs.getStringSet("favs", emptySet())?.toSet() ?: emptySet()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Acento, background = Fondo, surface = Fondo)) {
                if (nombre.isBlank()) Bienvenida() else Box {
                    Pantalla()
                    if (grande) Sonando()
                }
            }
        }
    }

    // Perfil guardado solo en este móvil, sin contraseña.
    @Composable
    private fun Bienvenida() {
        var escrito by rememberSaveable { mutableStateOf("") }
        fun entrar() {
            nombre = escrito.trim().ifEmpty { "Papá" }
            prefs.edit().putString("nombre", nombre).apply()
        }
        Column(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF7A2E4E), Fondo, Color(0xFF0B070B))))
                .safeDrawingPadding().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.size(140.dp))
            Text("Radio Papá", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
            Text("¿Cómo te llamas?", color = Color.White, fontSize = 22.sp, modifier = Modifier.padding(vertical = 20.dp))
            OutlinedTextField(
                value = escrito, onValueChange = { escrito = it }, singleLine = true, shape = CircleShape,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 24.sp),
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = { entrar() }, modifier = Modifier.fillMaxWidth().padding(top = 20.dp).height(64.dp)) {
                Text("Entrar", fontSize = 24.sp)
            }
        }
    }

    @Composable
    private fun Estrella(e: Emisora, modifier: Modifier = Modifier) {
        Box(modifier.size(48.dp).clip(CircleShape).clickable { marcar(e) }, contentAlignment = Alignment.Center) {
            Text(if (e.url in favs) "★" else "☆", color = Color(0xFFFFD54F), fontSize = 30.sp)
        }
    }

    @Composable
    private fun Pantalla() {
        var pestana by rememberSaveable { mutableStateOf(1) }
        var creditos by remember { mutableStateOf(false) }
        val posiciones = remember { List(4) { LazyGridState() } }
        val saludo = remember {
            when (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) {
                in 6..12 -> "Buenos días"
                in 13..20 -> "Buenas tardes"
                else -> "Buenas noches"
            }
        }
        Column(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF7A2E4E), Fondo, Color(0xFF0B070B))))
                .safeDrawingPadding().padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.padding(end = 12.dp).size(64.dp))
                Column(Modifier.weight(1f)) {
                    Text("$saludo, $nombre", modifier = Modifier.clickable { nombre = "" }, color = Acento, fontSize = 17.sp)
                    Text("Radio Papá", color = Crema, fontSize = 32.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Serif)
                }
                TextButton(onClick = { creditos = true }) { Text("ⓘ", fontSize = 22.sp, color = Color.Gray) }
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 10.dp)
                    .clip(CircleShape).background(Color(0x1FFFFFFF)).padding(4.dp)
            ) {
                listOf("★", "España", "Chile", "Todas").forEachIndexed { i, titulo ->
                    Box(
                        Modifier.weight(1f).height(52.dp).clip(CircleShape)
                            .background(if (pestana == i) Degradado else SolidColor(Color.Transparent))
                            .clickable { pestana = i },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(titulo, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = posiciones[pestana],
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (pestana) {
                    0 -> {
                        val mias = (ESPANA + CHILE + todas).distinctBy { it.url }.filter { it.url in favs }
                        if (mias.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                            Text("Toca la ☆ de una radio para guardarla aquí.", color = Color.White, fontSize = 20.sp)
                        } else favoritas(mias)
                    }
                    1 -> favoritas(ESPANA)
                    2 -> favoritas(CHILE)
                    else -> directorio()
                }
            }
            Reproductor()
        }
        if (creditos) AlertDialog(
            onDismissRequest = { creditos = false },
            confirmButton = { TextButton(onClick = { creditos = false }) { Text("Cerrar") } },
            title = { Text("Créditos") },
            text = { Text("Based on SimpMusic by maxrave-dev - https://github.com/maxrave-dev/SimpMusic\nLicencia GPL-3.0") }
        )
    }

    // Cada emisora tiene siempre el mismo color.
    private fun colores(e: Emisora) = Paletas[(e.nombre.hashCode() and Int.MAX_VALUE) % Paletas.size]

    // Logo de la emisora; si no carga, se ve su inicial.
    @Composable
    private fun Logo(e: Emisora, lado: Dp) {
        var cargado by remember(e.logo) { mutableStateOf(false) }
        Box(
            Modifier.size(lado).clip(CircleShape).background(if (cargado) Color.White else Color(0x40000000)),
            contentAlignment = Alignment.Center
        ) {
            if (!cargado) Text(e.nombre.take(1).uppercase(), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
            if (e.logo.isNotBlank()) AsyncImage(
                model = e.logo,
                contentDescription = null,
                onSuccess = { cargado = true },
                modifier = Modifier.fillMaxSize().padding(lado / 7)
            )
        }
    }

    // Barras que se mueven mientras suena.
    @Composable
    private fun Ecualizador() {
        val t = rememberInfiniteTransition(label = "eq")
        Row(
            Modifier.height(22.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            listOf(420, 300, 520, 360).forEach { ms ->
                val h by t.animateFloat(0.2f, 1f, infiniteRepeatable(tween(ms), RepeatMode.Reverse), label = "barra")
                Box(Modifier.width(5.dp).fillMaxHeight(h).clip(CircleShape).background(Color.White))
            }
        }
    }

    private fun LazyGridScope.favoritas(lista: List<Emisora>) {
        items(lista) { e ->
            val on = actual == e.url
            Box(
                Modifier.height(156.dp).clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(colores(e)))
                    .border(if (on) 4.dp else 0.dp, if (on) Color.White else Color.Transparent, RoundedCornerShape(26.dp))
                    .clickable { abrir(e) }
                    .padding(14.dp)
            ) {
                Logo(e, 72.dp)
                Estrella(e, Modifier.align(Alignment.TopEnd))
                if (on) Box(Modifier.align(Alignment.CenterEnd)) { Ecualizador() }
                Text(
                    e.nombre, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold,
                    maxLines = 2, lineHeight = 23.sp, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
        }
    }

    private fun LazyGridScope.directorio() {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                OutlinedTextField(
                    value = busqueda,
                    onValueChange = { busqueda = it },
                    placeholder = { Text("🔍 Buscar radio…", fontSize = 20.sp) },
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 22.sp),
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Marca", "LOS40", "SER", "COPE", "Onda Cero", "esRadio").forEach { c ->
                        AssistChip(onClick = { busqueda = c }, label = { Text(c, fontSize = 17.sp) })
                    }
                    AssistChip(onClick = { busqueda = "" }, label = { Text("Todas", fontSize = 17.sp) })
                }
                if (aviso.isNotEmpty()) TextButton(onClick = { cargar() }) { Text(aviso, fontSize = 18.sp) }
            }
        }
        val q = sinTildes(busqueda.trim())
        val lista = if (q.isEmpty()) todas else todas.filter { q in it.clave }
        items(lista, span = { GridItemSpan(maxLineSpan) }) { e ->
            val on = actual == e.url
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(if (on) Degradado else SolidColor(Color(0x18FFFFFF)))
                    .clickable { abrir(e) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.clip(CircleShape).background(Brush.linearGradient(colores(e)))) { Logo(e, 56.dp) }
                Text(
                    e.nombre, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(horizontal = 14.dp)
                )
                if (on) Ecualizador()
                Estrella(e)
            }
        }
    }

    // Minirreproductor inspirado en el de SimpMusic
    @Composable
    private fun Reproductor() {
        val e = ultima ?: return
        val on = actual == e.url
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(32.dp))
                .background(Color(0x26FFFFFF)).clickable { grande = true }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Logo(e, 60.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(e.nombre, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(estado, color = Acento, fontSize = 15.sp, maxLines = 2)
            }
            Boton(e, on, 68.dp)
        }
    }

    @Composable
    private fun Boton(e: Emisora, on: Boolean, lado: Dp) {
        Box(
            Modifier.size(lado).clip(CircleShape).background(Color.White).clickable { tocar(e) },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(lado / 3)) {
                if (on) drawRect(Fondo)
                else drawPath(Path().apply {
                    moveTo(size.width * 0.15f, 0f)
                    lineTo(size.width, size.height / 2)
                    lineTo(size.width * 0.15f, size.height)
                    close()
                }, Fondo)
            }
        }
    }

    // Pantalla grande de la radio que suena.
    @Composable
    private fun Sonando() {
        val e = ultima ?: return
        val on = actual == e.url
        BackHandler { grande = false }
        val pulso by rememberInfiniteTransition(label = "pulso")
            .animateFloat(0.9f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "aro")
        val escala = if (on) pulso else 0.9f
        Column(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(colores(e)[0], Fondo, Color(0xFF0B070B))))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .safeDrawingPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(estado, color = Color.White, fontSize = 18.sp, textAlign = TextAlign.Center)
            Box(Modifier.size(270.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(270.dp * escala).clip(CircleShape).background(Color(0x14FFFFFF)))
                Box(Modifier.size(220.dp * escala).clip(CircleShape).background(Color(0x24FFFFFF)))
                Logo(e, 170.dp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    e.nombre, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.weight(1f)
                )
                Estrella(e)
            }
            Box(Modifier.height(22.dp)) { if (on) Ecualizador() }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { saltar(-1) }, modifier = Modifier.size(80.dp)) { Text("‹", color = Color.White, fontSize = 48.sp) }
                Boton(e, on, 104.dp)
                TextButton(onClick = { saltar(1) }, modifier = Modifier.size(80.dp)) { Text("›", color = Color.White, fontSize = 48.sp) }
            }
            Button(onClick = { grande = false }, modifier = Modifier.fillMaxWidth().height(60.dp)) {
                Text("Ver todas las radios", fontSize = 20.sp)
            }
        }
    }
}
