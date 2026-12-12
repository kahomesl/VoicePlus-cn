package voice.core.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

@Composable
fun GlassSheet(
  onDismissRequest: () -> Unit,
  sheetState: SheetState,
  modifier: Modifier = Modifier,
  sheetGesturesEnabled: Boolean = true,
  dragHandle: (@Composable () -> Unit)? = {
    BottomSheetDefaults.DragHandle(
      width = 38.dp,
      height = 5.dp,
      color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
    )
  },
  content: @Composable ColumnScope.() -> Unit,
) {
  ModalBottomSheet(
    modifier = modifier,
    sheetState = sheetState,
    onDismissRequest = onDismissRequest,
    sheetGesturesEnabled = sheetGesturesEnabled,
    shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
    containerColor = if (MaterialTheme.colorScheme.surface.luminance() < .4f) Color(0xFC17181E) else Color(0xFCF3F4F8),
    contentColor = MaterialTheme.colorScheme.onSurface,
    scrimColor = Color(0x60070A14),
    dragHandle = dragHandle,
    content = content,
  )
}
