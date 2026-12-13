package com.recipeatlas.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.domain.QuizGenerator
import com.recipeatlas.domain.QuizItem
import com.recipeatlas.domain.QuizKind
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.common.EmptyState
import kotlinx.coroutines.launch

private const val QUIZ_LENGTH = 10

@Composable
fun QuizScreen(nav: Nav) {
    val c = rememberContainer()
    val catalog by catalogState()
    val cat = catalog ?: return EmptyState(stringResource(R.string.loading_content))
    val stat by c.user.quiz.collectAsState(initial = null)
    var seed by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    val questions = remember(cat, seed) {
        val items = cat.recipes.filterNot { it.isUser }.map { QuizItem(it.id, it.title, it.country, cat.countryName(it.country), cat.cuisineName(it.cuisine)) }
        QuizGenerator.generate(items, QUIZ_LENGTH, seed)
    }
    var index by rememberSaveable(seed) { mutableIntStateOf(0) }
    var score by rememberSaveable(seed) { mutableIntStateOf(0) }
    var run by rememberSaveable(seed) { mutableIntStateOf(0) }
    var picked by rememberSaveable(seed, index) { mutableStateOf<Int?>(null) }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.quiz_title), nav.back) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (questions.isEmpty()) {
                EmptyState(stringResource(R.string.quiz_not_enough))
                return@Column
            }
            if (index >= questions.size) {
                Spacer(Modifier.height(32.dp))
                Text(stringResource(R.string.quiz_finished), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Text(stringResource(R.string.quiz_score, score, questions.size), style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                stat?.let { Text(stringResource(R.string.quiz_lifetime, it.correct), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Button(onClick = { seed = System.currentTimeMillis() }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.quiz_play_again)) }
                return@Column
            }
            val q = questions[index]
            LinearProgressIndicator(progress = { index.toFloat() / questions.size }, Modifier.fillMaxWidth())
            Text(stringResource(R.string.quiz_score, score, index), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                stringResource(
                    when (q.kind) {
                        QuizKind.DISH_TO_COUNTRY -> R.string.quiz_q_dish_country
                        QuizKind.COUNTRY_TO_DISH -> R.string.quiz_q_country_dish
                        QuizKind.DISH_TO_CUISINE -> R.string.quiz_q_dish_cuisine
                    },
                    q.subject,
                ),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
            )
            q.options.forEachIndexed { i, opt ->
                val p = picked
                val colors = when {
                    p == null -> ButtonDefaults.outlinedButtonColors()
                    i == q.answerIndex -> ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    i == p -> ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    else -> ButtonDefaults.outlinedButtonColors()
                }
                OutlinedButton(
                    onClick = {
                        if (picked != null) return@OutlinedButton
                        picked = i
                        val ok = i == q.answerIndex
                        if (ok) { score++; run++ } else run = 0
                        val r = run
                        c.appScope.launch { c.user.recordQuiz(ok, r) }
                    },
                    modifier = Modifier.fillMaxWidth(), colors = colors,
                ) { Text(opt, Modifier.padding(vertical = 6.dp), textAlign = TextAlign.Center) }
            }
            picked?.let { p ->
                Text(
                    if (p == q.answerIndex) stringResource(R.string.quiz_correct) else stringResource(R.string.quiz_wrong, q.options[q.answerIndex]),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (p == q.answerIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
                Button(onClick = { index++ }, Modifier.fillMaxWidth().align(Alignment.End)) { Text(stringResource(R.string.next)) }
            }
        }
    }
}
