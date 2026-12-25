package com.olaf.rereminder.ui.settings

import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.olaf.rereminder.R
import com.olaf.rereminder.ui.components.SectionCard
import com.olaf.rereminder.ui.components.SectionItem

private const val KOFI_URL = "https://ko-fi.com/professorquantumuniverse"

/**
 * One quiet row at the end of the settings that opens Ko-fi in the browser.
 *
 * Only APK builds contain it. Bundles for Google Play compile the empty version in
 * `src/supportOff` instead, see `forPlay` in build.gradle.kts.
 */
@Composable
fun SupportSection() {
    val context = LocalContext.current
    SectionCard {
        SectionItem(
            title = stringResource(R.string.support_title),
            subtitle = stringResource(R.string.support_summary),
            onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, KOFI_URL.toUri())) }
                    .onFailure {
                        Toast.makeText(context, R.string.reliability_screen_missing, Toast.LENGTH_SHORT).show()
                    }
            },
        )
    }
}
