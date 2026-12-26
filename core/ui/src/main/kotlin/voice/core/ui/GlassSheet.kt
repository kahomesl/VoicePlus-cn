package voice.core.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Explicit close buttons use the same exit animation as dragging the sheet down. */
@Composable
fun GlassSheet(
  onDismissRequest: () -> Unit,
  content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
  val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  val dismiss by rememberUpdatedState(onDismissRequest)
  var closing by remember { mutableStateOf(false) }
  var dismissed by remember { mutableStateOf(false) }
  fun finish() {
    if (!dismissed) {
      dismissed = true
      dismiss()
    }
  }
  GlassSheet(onDismissRequest = ::finish, sheetState = sheet) {
    content {
      if (!closing && !dismissed) {
        closing = true
        scope.launch {
          try {
            sheet.hide()
            if (!sheet.isVisible) finish()
          } finally {
            closing = false
          }
        }
      }
    }
  }
}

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
