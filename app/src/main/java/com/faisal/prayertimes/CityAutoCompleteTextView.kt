package com.faisal.prayertimes

import android.content.Context
import android.util.AttributeSet
import android.view.KeyEvent
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.textfield.MaterialAutoCompleteTextView

/** City search field that drops focus once both its dropdown and the keyboard are closed. */
class CityAutoCompleteTextView(context: Context, attrs: AttributeSet?) :
    MaterialAutoCompleteTextView(context, attrs) {

    override fun onKeyPreIme(keyCode: Int, event: KeyEvent): Boolean {
        val handled = super.onKeyPreIme(keyCode, event)
        if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            post { clearFocusIfClosed() }
        }
        return handled
    }

    fun clearFocusIfClosed() {
        val keyboardVisible = ViewCompat.getRootWindowInsets(this)
            ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        if (isFocused && !isPopupShowing && !keyboardVisible) clearFocus()
    }
}
