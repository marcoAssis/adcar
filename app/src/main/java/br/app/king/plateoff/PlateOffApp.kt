package br.app.king.plateoff

import android.app.Application
import br.app.king.plateoff.core.storage.TempStore
import br.app.king.plateoff.core.template.TemplateFonts
import kotlin.concurrent.thread

class PlateOffApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Limpa temporários de sessões interrompidas (crash, abandono) sem atrasar a abertura.
        thread(name = "temp-cleanup", isDaemon = true) { TempStore(this).cleanup() }
        // Fonte das artes carregada fora da thread principal; templates desenham com fallback até lá.
        thread(name = "template-fonts", isDaemon = true) { TemplateFonts.init(this) }
    }
}
