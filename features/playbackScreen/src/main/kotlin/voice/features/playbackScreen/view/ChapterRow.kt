// Adapted from PaulWoitaschek/Voice at 51cc5238 (GPL-3.0), modified for VoicePlus-cn.
package voice.features.playbackScreen.view

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import voice.core.strings.R
import voice.core.ui.glassSurface

@Composable
internal fun ChapterRow(
  chapterName: String?,
  chapterNumber: Int,
  chapterCount: Int,
  onSkipToPrevious: () -> Unit,
  onSkipToNext: () -> Unit,
  onChapterClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().glassSurface(RoundedCornerShape(22.dp), LocalPlayerBackdrop.current),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(
      onClick = onSkipToPrevious,
      modifier =
        Modifier.size(52.dp).testTag("previous_chapter"),
    ) {
      Icon(
        imageVector = Icons.Outlined.SkipPrevious,
        contentDescription = stringResource(R.string.previous_track),
      )
    }
    Surface(
      onClick = onChapterClick,
      modifier = Modifier.weight(1F).heightIn(min = 56.dp),
      shape = MaterialTheme.shapes.large,
      color = Color.Transparent,
      contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
      Row(
        modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AnimatedContent(
          modifier = Modifier.weight(1F),
          targetState = ChapterLabel(chapterNumber, chapterName),
          transitionSpec = {
            val forward = targetState.number >= initialState.number
            val enter =
              slideInHorizontally { width -> if (forward) width / 2 else -width / 2 } + fadeIn()
            val exit =
              slideOutHorizontally { width -> if (forward) -width / 2 else width / 2 } + fadeOut()
            (enter togetherWith exit).using(SizeTransform(clip = false))
          },
          contentAlignment = Alignment.CenterStart,
          label = "chapterLabel",
        ) { label ->
          Column {
            Text(
              modifier = Modifier.testTag("chapter_counter"),
              text = stringResource(R.string.playback_chapter_counter, label.number, chapterCount),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            if (label.name != null) {
              MarqueeText(
                text = label.name,
                style = MaterialTheme.typography.titleMedium,
              )
            }
          }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
          imageVector = Icons.Outlined.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    IconButton(
      onClick = onSkipToNext,
      modifier = Modifier.size(52.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.SkipNext,
        contentDescription = stringResource(R.string.next_track),
      )
    }
  }
}

private data class ChapterLabel(
  val number: Int,
  val name: String?,
)
