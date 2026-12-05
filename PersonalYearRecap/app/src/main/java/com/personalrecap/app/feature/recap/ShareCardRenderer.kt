package com.personalrecap.app.feature.recap

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.personalrecap.app.R
import java.io.File

data class ShareCardContent(
    val title: String,
    val bigText: String,
    val subtitle: String,
    val lines: List<String>,
    val footer: String,
)

/** Draws the recap card with plain android.graphics (deterministic, no Compose capture needed). */
object ShareCardRenderer {
    private const val W = 1080
    private const val H = 1350
    private const val MARGIN = 80f

    fun render(context: Context, c: ShareCardContent): File {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawRect(
            0f, 0f, W.toFloat(), H.toFloat(),
            Paint().apply { shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), 0xFF4C2BD9.toInt(), 0xFFB4236B.toInt(), Shader.TileMode.CLAMP) },
        )
        val extraBold = ResourcesCompat.getFont(context, R.font.be_vietnam_pro_extra_bold)
        val medium = ResourcesCompat.getFont(context, R.font.be_vietnam_pro_medium)
        val regular = ResourcesCompat.getFont(context, R.font.be_vietnam_pro_regular)

        fun paint(size: Float, typeface: android.graphics.Typeface?, alpha: Int = 255) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt(); this.alpha = alpha; textSize = size; this.typeface = typeface
        }

        var y = 120f
        fun block(text: String, p: TextPaint, gap: Float) {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, p, (W - 2 * MARGIN).toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
            canvas.save(); canvas.translate(MARGIN, y); layout.draw(canvas); canvas.restore()
            y += layout.height + gap
        }

        block(c.title, paint(52f, medium, 230), 40f)
        block(c.bigText, paint(150f, extraBold), 20f)
        block(c.subtitle, paint(46f, regular, 235), 90f)
        c.lines.forEach { block(it, paint(48f, medium), 28f) }

        val footerPaint = paint(34f, regular, 200)
        val footerLayout = StaticLayout.Builder.obtain(c.footer, 0, c.footer.length, footerPaint, (W - 2 * MARGIN).toInt()).build()
        canvas.save(); canvas.translate(MARGIN, H - 90f - footerLayout.height); footerLayout.draw(canvas); canvas.restore()

        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // keep the cache tidy
        val file = File(dir, "recap_${System.currentTimeMillis()}.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return file
    }

    fun shareIntent(context: Context, file: File, chooserTitle: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, chooserTitle)
    }
}
