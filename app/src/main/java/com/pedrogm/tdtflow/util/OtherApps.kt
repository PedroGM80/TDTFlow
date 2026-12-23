package com.pedrogm.tdtflow.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/** Otra app de TeckelSoft publicada en Google Play. */
data class OtherApp(val name: String, val packageName: String) {
    /** Ficha en Play; el referrer permite ver en Play Console las instalaciones desde TDTFlow. */
    val storeUrl: String
        get() = "https://play.google.com/store/apps/details?id=$packageName" +
            "&referrer=utm_source%3Dtdtflow%26utm_medium%3Dmas_apps"
}

object OtherApps {
    val tarot = OtherApp("Tarot Gitano", "dev.pgm.gypsytarot")

    val all = listOf(
        tarot,
        OtherApp("Echar las Cartas", "com.teckelsoft.echarlascartas"),
        OtherApp("Runa del Norte", "com.teckelsoft.runadelnorte"),
        OtherApp("Farolero", "com.teckelsoft.farolero"),
        OtherApp("PoemBox", "dev.pgm.poembox"),
        OtherApp("FaceSpeak", "dev.pgm.facespeak")
    )
}

/** Abre la ficha de [app]; no hace nada si el dispositivo no tiene con qué abrirla. */
fun Context.openStorePage(app: OtherApp) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, app.storeUrl.toUri()))
    } catch (_: ActivityNotFoundException) {
        // Sin Play Store ni navegador (algunas TV): no hay nada que abrir.
    }
}
