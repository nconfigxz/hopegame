package ai.hopegame

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.View

/** Minimal first-frame shell. The black surface is intentional; feature UI lands in later milestones. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        window.setBackgroundDrawableResource(android.R.color.black)
        val surface = View(this).apply {
            setBackgroundColor(Color.BLACK)
            contentDescription = getString(R.string.app_name)
        }
        setContentView(surface)
    }
}
