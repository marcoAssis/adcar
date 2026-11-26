package br.app.king.plateoff.core.template

import android.content.Context
import android.graphics.Typeface
import br.app.king.plateoff.R
import java.io.File

/**
 * Fontes das artes: Plus Jakarta Sans (mesma família da interface, embutida; OFL). A fonte é variável e o Canvas
 * precisa de um Typeface por peso, criado com `wght` fixo a partir de uma cópia do arquivo no armazenamento privado.
 * Sem inicialização (ou se falhar), usa a sans-serif do sistema — as artes continuam corretas, só com outra fonte.
 */
object TemplateFonts {
    @Volatile var regular: Typeface = Typeface.create("sans-serif", Typeface.NORMAL); private set
    @Volatile var bold: Typeface = Typeface.create("sans-serif", Typeface.BOLD); private set
    @Volatile var black: Typeface = Typeface.create("sans-serif-black", Typeface.NORMAL); private set

    @Volatile private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            runCatching {
                val file = File(context.noBackupFilesDir, "fonts/plus_jakarta_sans.ttf")
                val bytes = context.resources.openRawResource(R.font.plus_jakarta_sans).use { it.readBytes() }
                if (!file.exists() || file.length() != bytes.size.toLong()) {
                    file.parentFile?.mkdirs()
                    val tmp = File(file.path + ".tmp")
                    tmp.writeBytes(bytes)
                    tmp.renameTo(file)
                }
                fun weight(w: Int) = Typeface.Builder(file).setFontVariationSettings("'wght' $w").setWeight(w).build()
                regular = weight(400)
                bold = weight(700)
                black = weight(800)
            }
            loaded = true
        }
    }
}
