package com.example.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryActionButton
import com.example.ui.theme.SteadyGuardTheme

/**
 * Calm local screen shown whenever SteadyGuard blocks an adult page (or in Test Mode preview).
 * Never stores or displays the blocked URL or browsing history.
 */
class BlockedActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val isPreview = intent?.getBooleanExtra(EXTRA_IS_PREVIEW, false) == true

        setContent {
            SteadyGuardTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_locked_peace),
                            contentDescription = "Calm horizon illustration",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(24.dp)),
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            text = if (isPreview) "Test block screen" else stringResource(R.string.blocked_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (isPreview) {
                                "This is what you'll see when SteadyGuard closes an adult site in Chrome, Samsung Internet, Firefox, and other browsers. Nothing is saved or sent anywhere."
                            } else {
                                stringResource(R.string.blocked_body)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(28.dp))
                        PrimaryActionButton(
                            text = if (isPreview) "Back to SteadyGuard" else "Go to home screen",
                            onClick = {
                                if (!isPreview) {
                                    startActivity(
                                        Intent(Intent.ACTION_MAIN).apply {
                                            addCategory(Intent.CATEGORY_HOME)
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                        },
                                    )
                                }
                                finish()
                            },
                            icon = Icons.Rounded.Home,
                            testTag = "blocked_go_home_button",
                        )
                        if (!isPreview) {
                            Spacer(modifier = Modifier.height(10.dp))
                            SecondaryActionButton(
                                text = "Close",
                                onClick = { finish() },
                                testTag = "blocked_close_button",
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_IS_PREVIEW = "extra_is_preview"
    }
}
