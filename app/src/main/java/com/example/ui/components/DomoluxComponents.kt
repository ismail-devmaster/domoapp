package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.DomoluxBorder
import com.example.ui.theme.DomoluxDeepNavy
import com.example.ui.theme.DomoluxError
import com.example.ui.theme.DomoluxGold
import com.example.ui.theme.DomoluxObsidian
import com.example.ui.theme.DomoluxSurface

/**
 * Obsidian canvas with a restrained champagne-gold atmospheric glow behind the brand emblem.
 */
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

@Composable
fun PinGateOverlay(
  errorMessage: String?,
  lockoutSeconds: Int,
  onSubmitPin: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var enteredPin by remember { mutableStateOf("") }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.fillMaxSize()
        .background(DomoluxObsidian.copy(alpha = 0.88f))
        .padding(24.dp),
  ) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(24.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = stringResource(R.string.pin_title),
              style = MaterialTheme.typography.headlineSmall,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("pin_close_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = stringResource(R.string.action_close),
            )
          }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = stringResource(R.string.pin_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(18.dp))

        // PIN dots indicator
        Row(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val dotCount = enteredPin.length.coerceAtLeast(4).coerceAtMost(8)
          repeat(dotCount) { index ->
            val filled = index < enteredPin.length
            Box(
              modifier =
                Modifier.size(14.dp)
                  .clip(CircleShape)
                  .background(
                    if (filled) MaterialTheme.colorScheme.primary else Color.Transparent
                  )
                  .border(
                    width = 1.5.dp,
                    color =
                      if (filled) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.outline,
                    shape = CircleShape,
                  )
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Box(modifier = Modifier.height(20.dp), contentAlignment = Alignment.Center) {
          if (!errorMessage.isNullOrEmpty()) {
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = DomoluxError,
              textAlign = TextAlign.Center,
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Tactile keypad with >= 48dp touch targets
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          rows.forEach { row ->
            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              row.forEach { digit ->
                Surface(
                  onClick = {
                    if (lockoutSeconds == 0 && enteredPin.length < 8) {
                      enteredPin += digit
                    }
                  },
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                  modifier =
                    Modifier.weight(1f).height(52.dp).testTag("pin_key_$digit"),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = digit,
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }
            }
          }
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            TextButton(
              onClick = { enteredPin = "" },
              modifier = Modifier.weight(1f).height(52.dp).testTag("pin_clear_button"),
            ) {
              Text(text = stringResource(R.string.action_cancel))
            }
            Surface(
              onClick = {
                if (lockoutSeconds == 0 && enteredPin.length < 8) {
                  enteredPin += "0"
                }
              },
              shape = MaterialTheme.shapes.small,
              color = MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.weight(1f).height(52.dp).testTag("pin_key_0"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = "0",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
            Surface(
              onClick = {
                if (enteredPin.isNotEmpty()) {
                  enteredPin = enteredPin.dropLast(1)
                }
              },
              shape = MaterialTheme.shapes.small,
              color = MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.weight(1f).height(52.dp).testTag("pin_backspace_button"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Backspace,
                  contentDescription = stringResource(R.string.cd_backspace),
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
          onClick = {
            val attempt = enteredPin
            enteredPin = ""
            onSubmitPin(attempt)
          },
          enabled = enteredPin.length >= 4 && lockoutSeconds == 0,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pin_unlock_button"),
        ) {
          Text(
            text = stringResource(R.string.pin_action_unlock),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}
