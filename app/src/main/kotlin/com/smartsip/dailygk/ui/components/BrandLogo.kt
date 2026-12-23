package com.smartsip.dailygk.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.R

/** The SmartSip logo tile (S-cup with steam and bulb on its glow). It carries its own background, so it looks identical in Light and Dark. */
@Composable
fun BrandLogo(size: Dp = 40.dp, modifier: Modifier = Modifier) {
    Image(painter = painterResource(R.drawable.ic_logo_symbol), contentDescription = null, modifier = modifier.size(size))
}

/** Logo + app name, for top bars. */
@Composable
fun BrandTitle(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BrandLogo(32.dp)
        androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
        androidx.compose.material3.Text(text)
    }
}
