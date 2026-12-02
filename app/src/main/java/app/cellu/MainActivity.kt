package app.cellu

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.cellu.ui.CelluTheme
import app.cellu.ui.CelluApp

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(app.cellu.data.Lang.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app.cellu.ui.UiPrefs.oled = app.cellu.data.Store.oled(this)
        setContent { CelluTheme { CelluApp() } }
    }
}
