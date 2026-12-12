// Adapted from PaulWoitaschek/Voice at 51cc5238 (GPL-3.0), modified for VoicePlus-cn.
package voice.features.playbackScreen.view

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import voice.core.strings.R

@Composable
internal fun ChapterRow(
  chapterName: String?,
  chapterNumber: Int,
  chapterCount: Int,
  onChapterClick: () -> Unit,
) {
  val colors = MaterialTheme.colorScheme
  Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onChapterClick),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    AnimatedContent(
      modifier = Modifier.weight(1f),
      targetState = ChapterLabel(chapterNumber, chapterName),
      transitionSpec = {
        val forward = targetState.number >= initialState.number
        val enter = slideInHorizontally { width -> if (forward) width / 8 else -width / 8 } + fadeIn()
        val exit = slideOutHorizontally { width -> if (forward) -width / 8 else width / 8 } + fadeOut()
        (enter togetherWith exit).using(SizeTransform(clip = true))
      },
      contentAlignment = Alignment.CenterStart,
      label = "chapterLabel",
    ) { label ->
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          modifier = Modifier.testTag("chapter_counter")
            .background(colors.primary.copy(alpha = .09f), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
          text = stringResource(R.string.playback_chapter_counter, label.number, chapterCount),
          style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
          color = colors.primary,
          fontWeight = FontWeight.SemiBold,
        )
        if (!label.name.isNullOrBlank()) {
          Spacer(Modifier.width(9.dp))
          MarqueeText(text = label.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
        }
      }
    }
    Spacer(Modifier.width(8.dp))
    Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = colors.onSurfaceVariant)
  }
}

private data class ChapterLabel(
  val number: Int,
  val name: String?,
)
