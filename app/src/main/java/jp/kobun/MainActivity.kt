package jp.kobun

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT).let { enableEdgeToEdge(it, it) }
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        setContent {
            // 見た目は明るい画面だけで作っているので、スマホの暗い画面の設定には合わせない
            MaterialTheme(AppColors) {
                Surface(Modifier.fillMaxSize().background(Backdrop), color = Color.Transparent, contentColor = AppColors.onBackground) {
                    Box(Modifier.safeDrawingPadding()) {
                        BackHandler(model.screen != Screen.HOME && model.screen != Screen.QUIZ) { model.home() }
                        when (model.screen) {
                            Screen.HOME -> HomeScreen(model)
                            Screen.QUIZ -> QuizScreen(model)
                            Screen.RESULT -> ResultScreen(model)
                            Screen.PRACTICE -> PracticeScreen(model)
                            Screen.RECORD -> RecordScreen(model)
                            Screen.WEAK -> WeakScreen(model)
                            Screen.NOTEBOOK -> NotebookScreen(model)
                            Screen.READING -> ReadingScreen(model)
                            Screen.SETTINGS -> SettingsScreen(model)
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.refreshDate()
    }
}
