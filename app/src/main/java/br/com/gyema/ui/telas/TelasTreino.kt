package br.com.gyema.ui.telas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.gyema.data.DetalheExercicioAluno
import br.com.gyema.data.EquipamentoDoExercicio
import br.com.gyema.data.Exercicio
import br.com.gyema.data.RepositorioAluno
import br.com.gyema.data.mensagemDeErro
import br.com.gyema.data.tentar
import br.com.gyema.ui.components.AbasSegmentadas
import br.com.gyema.ui.components.BotaoContorno
import br.com.gyema.ui.components.BotaoPrincipal
import br.com.gyema.ui.components.BotaoVoltarQuadrado
import br.com.gyema.ui.components.CardGyema
import br.com.gyema.ui.components.EstadoCarregando
import br.com.gyema.ui.components.EstadoErro
import br.com.gyema.ui.components.StatusAmbiente
import br.com.gyema.ui.components.formatarData
import br.com.gyema.ui.components.numeroBr
import br.com.gyema.ui.components.statusAmbiente
import br.com.gyema.ui.tema.*

@Composable
private fun CabecalhoTreino(titulo: String, onVoltar: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BotaoVoltarQuadrado(onVoltar)
        Spacer(Modifier.width(12.dp))
        Text(titulo, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

private fun textoStatus(status: String) = when (statusAmbiente(status)) {
    StatusAmbiente.Disponivel -> "Disponível"
    StatusAmbiente.Ocupado -> "Ocupado"
    StatusAmbiente.Manutencao -> "Em manutenção"
}

private fun corStatus(status: String) = when (statusAmbiente(status)) {
    StatusAmbiente.Disponivel -> Verde
    StatusAmbiente.Ocupado -> Laranja
    StatusAmbiente.Manutencao -> TextoSecundario
}

/** Carrega os dados do exercício com estados de carregando/erro. */
@Composable
private fun rememberDetalheExercicio(exercicioId: Int, comHistorico: Boolean): Triple<DetalheExercicioAluno?, String?, () -> Unit> {
    var detalhe by remember { mutableStateOf<DetalheExercicioAluno?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    var tentativa by remember { mutableIntStateOf(0) }
    LaunchedEffect(exercicioId, tentativa) {
        erro = null
        tentar { RepositorioAluno.detalheExercicio(exercicioId, comHistorico) }
            .onSuccess { detalhe = it }
            .onFailure { erro = mensagemDeErro(it) }
    }
    return Triple(detalhe, erro) { tentativa++ }
}

@Composable
fun TelaDetalhesExercicio(
    exercicioId: Int,
    observacoes: String? = null,
    tecnica: String? = null,
    onVoltar: () -> Unit
) {
    val (detalhe, erro, recarregar) = rememberDetalheExercicio(exercicioId, comHistorico = true)
    var aba by rememberSaveable { mutableIntStateOf(0) }
    val abrirLink = LocalUriHandler.current

    Column(
        Modifier.fillMaxSize().background(Fundo).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CabecalhoTreino(detalhe?.exercicio?.nome ?: "Exercício", onVoltar)
        when {
            erro != null -> EstadoErro(erro, onTentarNovamente = recarregar)
            detalhe == null -> EstadoCarregando()
            else -> {
                AbasSegmentadas(listOf("Vídeo", "Músculos", "Descrição", "Histórico"), aba) { aba = it }
                tecnica?.takeIf { it.isNotBlank() }?.let {
                    CardGyema(Modifier.fillMaxWidth(), fundo = LaranjaEscuro) {
                        Text("Técnica especial: $it", Modifier.padding(12.dp), fontSize = 12.sp, color = Laranja,
                            fontWeight = FontWeight.Bold)
                    }
                }
                when (aba) {
                    0 -> {
                        val comVideo = detalhe.equipamentos.filter { !it.videoUrl.isNullOrBlank() }
                        if (comVideo.isEmpty()) {
                            TextoVazio("Ainda não há vídeo demonstrativo cadastrado para este exercício.")
                        } else comVideo.forEach { eq ->
                            CardGyema(Modifier.fillMaxWidth(), onClick = { runCatching { abrirLink.openUri(eq.videoUrl!!) } }) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.PlayCircle, null, tint = Laranja, modifier = Modifier.size(36.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("Assistir vídeo", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text(eq.nome, fontSize = 12.sp, color = TextoSecundario)
                                    }
                                }
                            }
                        }
                    }
                    1 -> CardGyema(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Grupo muscular principal", fontSize = 12.sp, color = TextoSecundario)
                            Text(detalhe.exercicio.grupoMuscular, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            if (detalhe.equipamentos.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text("Equipamentos", fontSize = 12.sp, color = TextoSecundario)
                                detalhe.equipamentos.forEach { eq ->
                                    Text("${eq.nome} • ${eq.setorNome} — ${textoStatus(eq.status)}",
                                        fontSize = 13.sp, color = corStatus(eq.status))
                                }
                            }
                        }
                    }
                    2 -> {
                        val textos = buildList {
                            observacoes?.takeIf { it.isNotBlank() }?.let { add("Observações do instrutor" to it) }
                            detalhe.equipamentos.forEach { eq ->
                                eq.instrucoesUso?.takeIf { it.isNotBlank() }?.let { add("Como usar: ${eq.nome}" to it) }
                            }
                        }
                        if (textos.isEmpty()) TextoVazio("Ainda não há orientações cadastradas para este exercício.")
                        textos.forEach { (titulo, texto) ->
                            CardGyema(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(titulo, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(texto, fontSize = 13.sp, color = TextoSecundario)
                                }
                            }
                        }
                    }
                    else -> {
                        if (detalhe.historico.isEmpty()) TextoVazio("Você ainda não registrou séries deste exercício.")
                        detalhe.historico.groupBy { it.execucaoId }.forEach { (_, series) ->
                            CardGyema(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(formatarData(series.first().execucao.inicio), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    series.sortedBy { it.numeroSerie }.forEach { s ->
                                        Text(
                                            "Série ${s.numeroSerie}: ${s.repeticoes} repetições" +
                                                (s.cargaKg?.let { " • ${numeroBr(it)} kg" } ?: ""),
                                            fontSize = 12.sp, color = TextoSecundario
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextoVazio(texto: String) {
    Text(texto, fontSize = 13.sp, color = TextoSecundario, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
}

/** Lista de equipamentos do exercício que não podem ser usados agora (ocupado ou em manutenção). */
fun equipamentosIndisponiveis(detalhe: DetalheExercicioAluno): List<EquipamentoDoExercicio> =
    detalhe.equipamentos.filter { statusAmbiente(it.status) != StatusAmbiente.Disponivel }

/** O exercício está bloqueado quando tem equipamento cadastrado e nenhum deles está livre. */
fun exercicioBloqueado(detalhe: DetalheExercicioAluno): Boolean =
    detalhe.equipamentos.isNotEmpty() &&
        detalhe.equipamentos.none { statusAmbiente(it.status) == StatusAmbiente.Disponivel }

@Composable
fun TelaEquipamentoOcupado(
    exercicioId: Int,
    podeReorganizar: Boolean,
    onReorganizar: () -> Unit,
    onManterOrdem: () -> Unit
) {
    val (detalhe, erro, recarregar) = rememberDetalheExercicio(exercicioId, comHistorico = false)
    var verAlternativos by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(Fundo).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CabecalhoTreino("Equipamento indisponível", onManterOrdem)
        when {
            erro != null -> EstadoErro(erro, onTentarNovamente = recarregar)
            detalhe == null -> EstadoCarregando()
            else -> {
                CardGyema(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(60.dp).background(LaranjaEscuro, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Warning, null, tint = Laranja, modifier = Modifier.size(32.dp))
                        }
                        Text(detalhe.exercicio.nome, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        equipamentosIndisponiveis(detalhe).forEach { eq ->
                            Text("${eq.nome} (${eq.setorNome}) está ${textoStatus(eq.status).lowercase()}.",
                                fontSize = 13.sp, color = TextoSecundario, textAlign = TextAlign.Center)
                        }
                        Text(
                            if (podeReorganizar) "Quer deixar este exercício para o final e seguir com o próximo da ficha?"
                            else "Este é o último exercício da ficha. Você pode aguardar ou ver os alternativos.",
                            fontSize = 13.sp, textAlign = TextAlign.Center
                        )
                    }
                }
                if (podeReorganizar) BotaoPrincipal("Sim, reorganizar", onReorganizar, Modifier.fillMaxWidth())
                BotaoContorno("Manter a ordem", onManterOrdem, Modifier.fillMaxWidth())
                TextButton(onClick = { verAlternativos = !verAlternativos }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (verAlternativos) "Ocultar exercícios alternativos" else "Ver exercícios alternativos",
                        color = Laranja, fontSize = 13.sp)
                }
                if (verAlternativos) {
                    if (detalhe.alternativos.isEmpty() && detalhe.sugestoes.isEmpty()) {
                        TextoVazio("Não há exercícios alternativos cadastrados.")
                    }
                    if (detalhe.alternativos.isNotEmpty()) {
                        Text("Alternativos cadastrados pelo instrutor", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        detalhe.alternativos.forEach { ItemAlternativo(it, prescrito = true) }
                    }
                    if (detalhe.sugestoes.isNotEmpty()) {
                        Text("Sugestões do mesmo grupo muscular", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        detalhe.sugestoes.forEach { ItemAlternativo(it, prescrito = false) }
                    }
                    Text("A ficha não é alterada: converse com seu instrutor antes de trocar um exercício.",
                        fontSize = 11.sp, color = TextoSecundario)
                }
            }
        }
    }
}

@Composable
private fun ItemAlternativo(exercicio: Exercicio, prescrito: Boolean) {
    CardGyema(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(exercicio.nome, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(exercicio.grupoMuscular, fontSize = 12.sp, color = TextoSecundario)
            }
            if (!prescrito) Text("Não prescrito", fontSize = 10.sp, color = TextoSecundario)
        }
    }
}
