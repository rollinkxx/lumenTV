package com.rollinkxx.lumentv.ui.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollinkxx.lumentv.R
import com.rollinkxx.lumentv.core.TestTags
import com.rollinkxx.lumentv.ui.components.LumenLogo
import com.rollinkxx.lumentv.ui.components.StatusPill
import com.rollinkxx.lumentv.ui.theme.LumenColors

/** Launch screen: logo, progress, version label and the connection state. */
@Composable
fun SplashScreen(
    versionName: String,
    online: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        LumenColors.Primary.copy(alpha = 0.35f),
                        LumenColors.Background,
                        LumenColors.BackgroundDeep,
                    ),
                ),
            )
            .testTag(TestTags.SPLASH),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            LumenLogo(size = 96.dp, corner = 24.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.app_name),
                color = LumenColors.TextPrimary,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.app_tagline),
                color = LumenColors.TextSecondary,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(28.dp))
            CircularProgressIndicator(
                color = LumenColors.Cyan,
                strokeWidth = 3.dp,
                modifier = Modifier.size(34.dp),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.splash_loading),
                color = LumenColors.TextLight,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(18.dp))
            StatusPill(
                text = stringResource(
                    if (online) R.string.splash_status_online else R.string.splash_status_offline,
                ),
                color = if (online) LumenColors.Green else LumenColors.SoftRed,
                fontSize = 11.sp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.splash_version, versionName),
                color = LumenColors.TextSecondary,
                fontSize = 11.sp,
            )
        }
    }
}
