package app.cellu.data

import android.content.Context
import java.util.Locale

/** In-app language: "system", "he" or "en", independent of the phone's language. */
object Lang {
    fun wrap(base: Context): Context {
        val code = Store.lang(base)
        if (code == "system") return base
        val locale = Locale(code)
        Locale.setDefault(locale)
        val cfg = android.content.res.Configuration(base.resources.configuration)
        cfg.setLocale(locale)
        cfg.setLayoutDirection(locale)
        return base.createConfigurationContext(cfg)
    }
}
