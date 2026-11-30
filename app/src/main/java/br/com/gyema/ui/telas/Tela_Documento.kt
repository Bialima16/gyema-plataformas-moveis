package br.com.gyema.ui.telas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as CorAndroid
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.gyema.ui.components.BotaoVoltarQuadrado
import br.com.gyema.ui.components.EstadoCarregando
import br.com.gyema.ui.components.EstadoErro
import br.com.gyema.ui.tema.Fundo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Documentos em PDF guardados em app/src/main/assets/documentos. */
enum class DocumentoGyema(val chave: String, val titulo: String, val arquivo: String) {
    Termos("termos", "Termos de Uso", "documentos/termos.pdf"),
    Privacidade("privacidade", "Política de Privacidade", "documentos/privacidade.pdf"),
    Suporte("suporte", "Suporte TI", "documentos/suporte.pdf");

    companion object {
        fun de(chave: String) = entries.firstOrNull { it.chave == chave } ?: Termos
    }
}

/** Abre o PDF do asset e desenha cada página como imagem (PdfRenderer, nativo do Android). */
private suspend fun renderizarPdf(context: Context, caminhoAsset: String): List<ImageBitmap> = withContext(Dispatchers.IO) {
    // O PdfRenderer precisa de um arquivo: copia o asset para o cache
    val arquivo = File(context.cacheDir, caminhoAsset.substringAfterLast('/'))
    context.assets.open(caminhoAsset).use { entrada -> arquivo.outputStream().use { entrada.copyTo(it) } }
    ParcelFileDescriptor.open(arquivo, ParcelFileDescriptor.MODE_READ_ONLY).use { descritor ->
        PdfRenderer(descritor).use { pdf ->
            (0 until pdf.pageCount).map { i ->
                pdf.openPage(i).use { pagina ->
                    val largura = 1080
                    val altura = largura * pagina.height / pagina.width
                    val bitmap = Bitmap.createBitmap(largura, altura, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(CorAndroid.WHITE)
                    pagina.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap.asImageBitmap()
                }
            }
        }
    }
}

@Composable
fun TelaDocumento(tipo: String, onVoltar: () -> Unit) {
    val documento = DocumentoGyema.de(tipo)
    val context = LocalContext.current
    var paginas by remember { mutableStateOf<List<ImageBitmap>?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    var tentativa by remember { mutableIntStateOf(0) }

    LaunchedEffect(documento, tentativa) {
        erro = null
        runCatching { renderizarPdf(context, documento.arquivo) }
            .onSuccess { paginas = it }
            .onFailure { erro = "Não foi possível abrir o documento." }
    }

    Column(Modifier.fillMaxSize().background(Fundo).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BotaoVoltarQuadrado(onVoltar)
            Spacer(Modifier.width(12.dp))
            Text(documento.titulo, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        when {
            erro != null -> EstadoErro(erro!!, onTentarNovamente = { tentativa++ })
            paginas == null -> EstadoCarregando()
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(paginas!!) { pagina ->
                    Image(
                        pagina, contentDescription = documento.titulo,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.FillWidth
                    )
                }
            }
        }
    }
}
