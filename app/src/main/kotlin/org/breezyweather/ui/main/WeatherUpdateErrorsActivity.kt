/*
 * This file is part of Breezy Weather.
 *
 * Breezy Weather is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as published by the
 * Free Software Foundation, version 3 of the License.
 *
 * Breezy Weather is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Breezy Weather. If not, see <https://www.gnu.org/licenses/>.
 */

package org.breezyweather.ui.main

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.breezyweather.R
import org.breezyweather.common.activities.BreezyActivity
import org.breezyweather.ui.theme.compose.BreezyWeatherTheme
import java.io.IOException

class WeatherUpdateErrorsActivity : BreezyActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val reportUri = intent.data

        setContent {
            BreezyWeatherTheme {
                val report by produceState<String?>(null, reportUri) {
                    value = withContext(Dispatchers.IO) {
                        val text = try {
                            reportUri?.let { uri ->
                                contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            }
                        } catch (_: IOException) {
                            null
                        } catch (_: SecurityException) {
                            null
                        }
                        text?.takeIf { it.isNotBlank() }
                            ?: getString(R.string.weather_refresh_error_details_unavailable)
                    }
                }
                AlertDialog(
                    onDismissRequest = ::finish,
                    title = { Text(stringResource(R.string.dialog_refresh_error_details_title)) },
                    text = {
                        val details = report
                        if (details != null) {
                            Text(details, modifier = Modifier.verticalScroll(rememberScrollState()))
                        } else {
                            CircularProgressIndicator()
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = ::finish) { Text(stringResource(R.string.action_close)) }
                    }
                )
            }
        }
    }
}
