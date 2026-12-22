package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.DomoluxBorder
import com.example.ui.theme.DomoluxDeepNavy
import com.example.ui.theme.DomoluxGold
import com.example.ui.theme.DomoluxObsidian
import com.example.ui.theme.DomoluxSurface

@Composable
fun DomoluxAtmosphericBackground(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.radialGradient(
            colors = listOf(Color(0xFF1A2233), DomoluxDeepNavy, DomoluxObsidian),
            radius = 1100f,
          )
        )
  ) {
    content()
  }
}

@Composable
fun DomoluxBrandMark(
  size: Dp = 76.dp,
  showTagline: Boolean = true,
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier,
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = DomoluxObsidian,
      border = BorderStroke(1.dp, DomoluxGold.copy(alpha = 0.45f)),
      tonalElevation = 4.dp,
      modifier = Modifier.size(size),
    ) {
      Image(
        painter = painterResource(id = R.drawable.domolux_icon_foreground_1797962089260),
        contentDescription = stringResource(R.string.cd_brand_logo),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = stringResource(R.string.brand_title),
      style = MaterialTheme.typography.headlineMedium,
      color = MaterialTheme.colorScheme.onBackground,
      letterSpacing = 5.sp,
      fontWeight = FontWeight.SemiBold,
    )
    if (showTagline) {
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.brand_tagline),
        style = MaterialTheme.typography.labelSmall,
        color = DomoluxGold.copy(alpha = 0.85f),
        letterSpacing = 2.4.sp,
      )
    }
  }
}

@Composable
fun StatusPill(
  label: String,
  dotColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = DomoluxSurface.copy(alpha = 0.9f),
    shape = RoundedCornerShape(50),
    border = BorderStroke(1.dp, DomoluxBorder),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
      Box(
        modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
