package com.papa.radio

data class Emisora(val nombre: String, val url: String, val hls: Boolean = false, val logo: String = "") {
    val clave by lazy { sinTildes(nombre) }
}

// Para buscar "clasica" y encontrar "Clásica".
fun sinTildes(t: String) = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "").lowercase()

private const val RTVE = "https://rtvelivestream.rtve.es/rtvesec/rne"
private const val TRITON = "https://playerservices.streamtheworld.com/api/livestream-redirect"

// Icono de la web de cada emisora.
private fun icono(web: String) = "https://www.google.com/s2/favicons?domain=$web&sz=128"

// Para añadir o quitar radios, edita estas dos listas.
val ESPANA = listOf(
    Emisora("Radio Nacional", "$RTVE/rne_r1_main.m3u8", logo = icono("rtve.es")),
    Emisora("Cadena SER", "$TRITON/CADENASER.mp3", logo = icono("cadenaser.com")),
    Emisora("COPE", "https://flucast09-h-cloud.flumotion.com/cope/net1.mp3", logo = icono("cope.es")),
    Emisora("Onda Cero", "https://radio-atres-live.ondacero.es/api/livestream-redirect/OCAAC.aac", logo = icono("ondacero.es")),
    Emisora("Radio 3", "$RTVE/rne_r3_main.m3u8", logo = icono("rtve.es")),
    Emisora("Radio Clásica", "$RTVE/rne_r2_main.m3u8", logo = icono("rtve.es")),
    Emisora("Radio Marca", "$TRITON/RADIOMARCA_NACIONAL.mp3", logo = icono("marca.com")),
    Emisora("LOS40", "$TRITON/LOS40.mp3", logo = icono("los40.com")),
    Emisora("LOS40 Classic", "$TRITON/LOS40_CLASSIC.mp3", logo = icono("los40.com")),
    Emisora("Cadena Dial", "$TRITON/CADENADIAL.mp3", logo = icono("cadenadial.com")),
    Emisora("Cadena 100", "https://cadena100-cope.flumotion.com/playlist.m3u8", logo = icono("cadena100.es")),
    Emisora("Europa FM", "https://radio-atres-live.ondacero.es/api/livestream-redirect/EFMAAC.aac", logo = icono("europafm.com")),
    Emisora("Rock FM", "https://rockfm-cope.flumotion.com/playlist.m3u8", logo = icono("rockfm.fm")),
    Emisora("Kiss FM", "https://kissfm.kissfmradio.cires21.com/kissfm.mp3", logo = icono("kissfm.es")),
    Emisora("Hit FM", "https://kissfm.kissfmradio.cires21.com/hitfm.mp3", logo = icono("hitfm.es")),
    Emisora("MegaStar", "https://megastar-cope.flumotion.com/playlist.m3u8", logo = icono("megastar.fm")),
    Emisora("Melodía FM", "https://radio-atres-live.ondacero.es/api/livestream-redirect/MELODIA_FMAAC.aac", logo = icono("melodia-fm.com")),
    Emisora("esRadio", "https://libertaddigital-radio-live1.flumotion.com/libertaddigital/ld-live1-high.mp3", logo = icono("esradio.libertaddigital.com")),
)
val CHILE = listOf(
    Emisora("Bío-Bío", "https://redirector.dps.live/biobiosantiago/mp3/icecast.audio", logo = icono("biobiochile.cl")),
    Emisora("Cooperativa", "http://redirector.dps.live/cooperativafm/mp3/icecast.audio", logo = icono("cooperativa.cl")),
    Emisora("ADN", "$TRITON/ADN_SC", logo = icono("adnradio.cl")),
    Emisora("Pudahuel", "$TRITON/PUDAHUEL_SC", logo = icono("pudahuel.cl")),
    Emisora("Corazón", "$TRITON/CORAZON_SC", logo = icono("corazon.cl")),
    Emisora("Carolina", "http://unlimited3-cl.dps.live/carolinafm/aac/icecast.audio", logo = icono("carolina.cl")),
    Emisora("FM Dos", "$TRITON/FMDOS_SC", logo = icono("fmdos.cl")),
    Emisora("Imagina", "$TRITON/IMAGINA_SC", logo = icono("radioimagina.cl")),
    Emisora("Rock & Pop", "$TRITON/ROCK_AND_POP_SC", logo = icono("rockandpop.cl")),
    Emisora("Activa", "$TRITON/ACTIVA_SC", logo = icono("radioactiva.cl")),
    Emisora("Futuro", "$TRITON/FUTURO_SC", logo = icono("futuro.cl")),
    Emisora("Concierto", "$TRITON/CONCIERTO_SC", logo = icono("concierto.cl")),
    Emisora("LOS40 Chile", "$TRITON/LOS40_CHILE_SC", logo = icono("los40.cl")),
    Emisora("Agricultura", "http://unlimited4-cl.dps.live/agricultura/mp3/icecast.audio", logo = icono("radioagricultura.cl")),
)
