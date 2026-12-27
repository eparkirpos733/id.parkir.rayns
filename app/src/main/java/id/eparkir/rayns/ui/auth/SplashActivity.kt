package id.eparkir.rayns.ui.auth

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import id.eparkir.rayns.R
import id.eparkir.rayns.data.auth.AuthSessionStore
import id.eparkir.rayns.ui.dashboard.MainActivity

class SplashActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private val pindahHalaman = Runnable {
        if (isFinishing || isDestroyed) return@Runnable

        val sessionStore = AuthSessionStore(applicationContext)
        val sesiAktif = sessionStore.getUser()
        val tokenAktif = sessionStore.getToken()

        val tujuan = if (sesiAktif != null && tokenAktif.isNotBlank() && !sessionStore.isTokenExpired()) {
            Intent(this, MainActivity::class.java).apply {
                putExtra("EMAIL_AKUN", sesiAktif.email)
            }
        } else {
            Intent(this, LoginActivity::class.java)
        }

        startActivity(tujuan)
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        handler.postDelayed(pindahHalaman, 1200L)
    }

    override fun onDestroy() {
        handler.removeCallbacks(pindahHalaman)
        super.onDestroy()
    }
}
