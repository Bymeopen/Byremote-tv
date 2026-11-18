package id.byremote.tv

import android.app.Activity

/** Tempat UI Compose (M6). Sementara hanya menandai UI terlihat agar layanan latar tahu kapan boleh berhenti. */
class MainActivity : Activity() {
    override fun onStart() {
        super.onStart()
        (application as ByremoteApp).container.uiVisible = true
    }

    override fun onStop() {
        (application as ByremoteApp).container.uiVisible = false
        super.onStop()
    }
}
