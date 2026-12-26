package voice.features.bookOverview.shelves

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kyant.backdrop.backdrops.LayerBackdrop
import voice.core.data.BookId
import voice.core.data.LibraryOrganisation
import voice.core.data.LibraryShelf
import voice.core.data.ShelfSort
import voice.core.ui.GlassAlertDialog
import voice.core.ui.GlassSheet
import voice.core.ui.GlassTopAppBar
import voice.core.ui.libraryAccent
import voice.core.ui.libraryAction
import voice.core.ui.libraryGlass
import voice.features.bookOverview.bottomSheet.LibraryActionRow
import voice.features.bookOverview.bottomSheet.LibrarySheetContent
import voice.features.bookOverview.overview.BookOverviewItemViewState
import voice.features.bookOverview.overview.BookOverviewLayoutMode
import voice.core.strings.R as StringsR

internal val SearchRowHeight = 54.dp

@Composable
private fun BarButton(
  onClick: () -> Unit,
  enabled: Boolean = true,
  content: @Composable () -> Unit,
) {
  val source = remember { MutableInteractionSource() }
  val pressed by source.collectIsPressedAsState()
  val scale by animateFloatAsState(
    if (pressed) .90f else 1f,
    spring(dampingRatio = .72f, stiffness = 550f),
    label = "Toolbar press",
  )
  IconButton(
    onClick = onClick,
    enabled = enabled,
    interactionSource = source,
    modifier = if (enabled) Modifier else Modifier.clearAndSetSemantics {},
  ) {
    Box(
      Modifier.size(42.dp).graphicsLayer {
        scaleX = scale
        scaleY = scale
      }.libraryGlass(CircleShape),
      contentAlignment = Alignment.Center,
    ) { content() }
  }
}

@Composable
internal fun ShelfLibraryBar(
  backdrop: LayerBackdrop?,
  fold: Float,
  model: ShelfViewModel,
  organisation: LibraryOrganisation,
  onSearch: () -> Unit,
  onSettings: () -> Unit,
  onImport: () -> Unit,
  onAddToSeries: () -> Unit,
  onRemoveSelection: () -> Unit,
) {
  var menu by remember { mutableStateOf(false) }
  Column {
    if (!model.selecting && !model.organising) {
      // Overlap the two visual states, with only one set of controls receiving input.
      val compactAlpha = ((fold - .40f) / .32f).coerceIn(0f, 1f)
      val compact = fold >= .5f
      val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
      val titleSize = remember { TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 36.sp) }
      val accent = libraryAccent()
      val searchLabel = stringResource(StringsR.string.library_search)
      val filter: @Composable (Boolean) -> Unit = { enabled ->
        BarButton(onClick = { model.dialog = ShelfDialog.Filter }, enabled = enabled) {
          Icon(
            Icons.Outlined.Tune,
            stringResource(StringsR.string.library_filter),
            tint = if (model.filter == ShelfFilter.ALL) MaterialTheme.colorScheme.onSurface else accent,
          )
        }
      }
      Column(
        Modifier.fillMaxWidth().windowInsetsPadding(TopAppBarDefaults.windowInsets)
          .padding(start = 18.dp, end = 12.dp, top = 5.dp, bottom = 4.dp),
      ) {
        Row(
          Modifier.fillMaxWidth().height(48.dp),
          horizontalArrangement = Arrangement.spacedBy(3.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            stringResource(StringsR.string.library_title),
            modifier = Modifier.weight(1f).semantics { heading() }.graphicsLayer {
              transformOrigin = TransformOrigin(if (rtl) 1f else 0f, .5f)
              scaleX = 1f - fold * (10f / 36f)
              scaleY = scaleX
            },
            style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = (-1.1).sp),
            autoSize = titleSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (compactAlpha > 0f) {
            Row(
              Modifier.graphicsLayer { alpha = compactAlpha },
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              BarButton(onClick = onSearch, enabled = compact) {
                Icon(Icons.Outlined.Search, searchLabel)
              }
              filter(compact)
            }
          }
          BarButton(onClick = onSettings) {
            Icon(Icons.Outlined.Settings, stringResource(StringsR.string.action_settings))
          }
          BarButton(onClick = onImport) {
            Icon(Icons.Outlined.Add, stringResource(StringsR.string.library_add_audiobooks), Modifier.size(28.dp), tint = accent)
          }
        }
        if (fold >= .65f) {
          Spacer(Modifier.height(SearchRowHeight * (1f - fold)))
        } else {
          Row(
            Modifier.fillMaxWidth().height(SearchRowHeight * (1f - fold)).clipToBounds()
              .wrapContentHeight(Alignment.Bottom, unbounded = true)
              .height(SearchRowHeight)
              .graphicsLayer {
                alpha = (1f - fold * 1.55f).coerceAtLeast(0f)
                scaleX = 1f - .10f * fold
                scaleY = 1f - .15f * fold
              },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              Modifier.weight(1f).libraryGlass(CircleShape)
                .then(if (compact) Modifier.clearAndSetSemantics {} else Modifier)
                .clickable(enabled = !compact, role = Role.Button, onClick = onSearch)
                .padding(horizontal = 14.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Outlined.Search, searchLabel, tint = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(
                stringResource(StringsR.string.search_hint),
                modifier = Modifier.clearAndSetSemantics { },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            filter(!compact)
          }
        }
      }
    } else {
      GlassTopAppBar(
        backdrop = backdrop,
        title = {
          Text(
            if (model.selecting) {
              pluralStringResource(
                StringsR.plurals.library_selected,
                model.selected.size,
                model.selected.size,
              )
            } else {
              stringResource(StringsR.string.library_organise)
            },
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = MaterialTheme.typography.titleMedium.fontSize),
            overflow = TextOverflow.Ellipsis,
          )
        },
        navigationIcon = if (model.selecting) {
          {
            IconButton(onClick = model::cancelSelection) {
              Icon(Icons.Outlined.Close, stringResource(StringsR.string.library_cancel_selection))
            }
          }
        } else {
          null
        },
        actions = {
          if (model.selecting && model.selectionDestination == null) {
            IconButton(onClick = onRemoveSelection, enabled = model.selected.isNotEmpty() && !model.busy) {
              Icon(Icons.Outlined.Delete, stringResource(StringsR.string.library_remove_selected))
            }
          }
          if (model.selecting && !model.individualSelection) {
            TextButton(onClick = model::moveSelection, enabled = model.selected.isNotEmpty() && !model.busy) {
              Text(
                if (model.selectionDestination == null) {
                  stringResource(StringsR.string.library_move)
                } else {
                  stringResource(StringsR.string.series_done_adding)
                },
              )
            }
          } else if (model.organising) {
            TextButton(onClick = model::finishOrganising) { Text(stringResource(StringsR.string.series_done_adding)) }
          }
          // Only selecting and organising have extra actions; the plain library has none left to hide.
          if ((model.selecting && !model.individualSelection) || model.organising) {
            Box {
              IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreHoriz, stringResource(StringsR.string.library_options)) }
              DropdownMenu(menu, onDismissRequest = { menu = false }) {
                fun action(block: () -> Unit): () -> Unit = {
                  menu = false
                  block()
                }
                if (model.selecting) {
                  DropdownMenuItem(text = {
                    Text(stringResource(StringsR.string.library_add_to_series))
                  }, enabled = model.selected.isNotEmpty(), onClick = action(onAddToSeries))
                } else if (model.organising) {
                  DropdownMenuItem(
                    text = { Text(stringResource(StringsR.string.library_new_shelf)) },
                    onClick = action {
                      model.dialog =
                        ShelfDialog.Name(null)
                    },
                  )
                  DropdownMenuItem(
                    text = { Text(stringResource(StringsR.string.library_reorder_shelves)) },
                    enabled = organisation.shelves.size > 2,
                    onClick = action {
                      model.beginOrder(
                        null,
                        organisation.shelves.filterNot {
                          it.id == LibraryShelf.OTHER
                        }.sortedBy { it.position }.map { it.id },
                      )
                    },
                  )
                  DropdownMenuItem(text = {
                    Text(stringResource(StringsR.string.library_select_books))
                  }, onClick = action { model.beginSelection() })
                }
              }
            }
          }
        },
      )
    }
    if (model.organising) {
      Text(
        stringResource(StringsR.string.library_organise_hint),
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    } else if (model.selecting && model.selectionDestination != null) {
      Text(
        stringResource(
          StringsR.string.library_add_to_shelf,
          organisation.shelves.find {
            it.id == model.selectionDestination
          }?.name.orEmpty().ifEmpty { stringResource(StringsR.string.library_other) },
        ),
        Modifier.padding(horizontal = 16.dp),
        style = MaterialTheme.typography.bodyMedium,
      )
    } else if (model.filter != ShelfFilter.ALL) {
      Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
          if (model.filter ==
            ShelfFilter.COMPLETED
          ) {
            stringResource(StringsR.string.library_completed_filter)
          } else {
            stringResource(StringsR.string.library_not_started_filter)
          },
          Modifier.weight(1f),
          style = MaterialTheme.typography.labelLarge,
        )
        TextButton(onClick = { model.filter = ShelfFilter.ALL }) { Text(stringResource(StringsR.string.library_reset)) }
      }
    }
  }
}

@Composable
internal fun ShelfControls(
  model: ShelfViewModel,
  organisation: LibraryOrganisation,
  sections: List<LibrarySection>,
  books: Map<BookId, State<BookOverviewItemViewState>>,
  layout: BookOverviewLayoutMode,
  columns: Int,
) {
  val other = stringResource(StringsR.string.library_other)
  fun name(id: String?) = organisation.shelves.find { it.id == id }?.name.orEmpty().ifEmpty { other }
  val dialog = model.dialog
  if (dialog is ShelfDialog.Name) {
    GlassAlertDialog(
      onDismissRequest = model::dismiss,
      title = {
        Text(
          if (dialog.id ==
            null
          ) {
            stringResource(StringsR.string.library_new_shelf)
          } else {
            stringResource(StringsR.string.library_rename_shelf)
          },
        )
      },
      text = {
        Column {
          OutlinedTextField(
            dialog.name,
            onValueChange = model::nameChanged,
            label = { Text(stringResource(StringsR.string.library_shelf_name)) },
            singleLine = true,
            isError =
            model.error != null,
            enabled = !model.busy,
          )
          model.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
      },
      confirmButton = {
        TextButton(onClick = model::saveName, enabled = dialog.name.isNotBlank() && !model.busy) {
          Text(
            if (dialog.id ==
              null
            ) {
              stringResource(StringsR.string.library_create)
            } else {
              stringResource(StringsR.string.character_save)
            },
          )
        }
      },
      dismissButton = {
        TextButton(onClick = model::dismiss, enabled = !model.busy) { Text(stringResource(StringsR.string.dialog_cancel)) }
      },
    )
  } else if (dialog is ShelfDialog.Remove) {
    GlassAlertDialog(
      onDismissRequest = model::dismiss,
      title = { Text(stringResource(StringsR.string.library_remove_shelf_title, name(dialog.id))) },
      text = { Text(stringResource(StringsR.string.library_remove_shelf_message)) },
      confirmButton = {
        TextButton(onClick = {
          model.removeShelf(dialog.id)
        }, enabled = !model.busy) { Text(stringResource(StringsR.string.library_remove_shelf)) }
      },
      dismissButton = {
        TextButton(onClick = model::dismiss, enabled = !model.busy) { Text(stringResource(StringsR.string.dialog_cancel)) }
      },
    )
  } else if (dialog != null) {
    GlassSheet(
      onDismissRequest = model::dismiss,
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      dragHandle = null,
    ) {
      LibrarySheetContent {
        val title = when (dialog) {
          is ShelfDialog.Menu -> name(dialog.id)
          is ShelfDialog.Sort -> stringResource(StringsR.string.library_sort_shelf, name(dialog.id))
          is ShelfDialog.Move -> stringResource(StringsR.string.shelf_move)
          ShelfDialog.Filter -> stringResource(StringsR.string.library_filter)
        }
        Text(
          title,
          Modifier.padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 12.dp).semantics { heading() },
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Column(
          Modifier.padding(horizontal = 16.dp).padding(bottom = 18.dp).libraryGlass(RoundedCornerShape(24.dp))
            .verticalScroll(rememberScrollState()).padding(6.dp),
        ) {
          when (dialog) {
            is ShelfDialog.Menu -> {
              LibraryActionRow(stringResource(StringsR.string.library_sort), Icons.AutoMirrored.Outlined.Sort) {
                model.dialog =
                  ShelfDialog.Sort(dialog.id)
              }
              LibraryActionRow(
                if (model.filter == ShelfFilter.ALL) {
                  stringResource(StringsR.string.library_rearrange)
                } else {
                  stringResource(StringsR.string.library_show_all_rearrange)
                },
                Icons.Outlined.DragIndicator,
              ) {
                model.filter = ShelfFilter.ALL
                val all = librarySections(books, emptyList(), organisation, ShelfFilter.ALL).find { it.id == dialog.id }
                model.beginOrder(dialog.id, all?.entries.orEmpty().map { it.itemId })
              }
              LibraryActionRow(stringResource(StringsR.string.series_add_books), Icons.Outlined.Add) { model.addToShelf(dialog.id) }
              LibraryActionRow(stringResource(StringsR.string.library_organise), Icons.AutoMirrored.Outlined.LibraryBooks) {
                model.dismiss()
                model.beginOrganising()
              }
              if (dialog.id != LibraryShelf.OTHER) {
                LibraryActionRow(stringResource(StringsR.string.library_rename), Icons.Outlined.Edit) {
                  model.dialog =
                    ShelfDialog.Name(dialog.id, name(dialog.id))
                }
                LibraryActionRow(stringResource(StringsR.string.library_remove_shelf), Icons.Outlined.Delete, destructive = true) {
                  model.dialog =
                    ShelfDialog.Remove(dialog.id)
                }
              }
            }
            is ShelfDialog.Sort -> {
              ShelfSort.entries.forEach { sort ->
                ShelfChoice(sort.label, organisation.shelves.find { it.id == dialog.id }?.sort == sort) { model.sort(dialog.id, sort) }
              }
            }
            is ShelfDialog.Move -> {
              Text(
                stringResource(StringsR.string.library_series_move_together),
                Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
              )
              organisation.shelves.sortedBy {
                it.position
              }.forEach { shelf ->
                LibraryActionRow(name(shelf.id), Icons.Outlined.Folder, enabled = !model.busy) { model.moveTo(shelf.id) }
              }
            }
            ShelfDialog.Filter -> {
              listOf(
                ShelfFilter.ALL to stringResource(StringsR.string.library_all),
                ShelfFilter.NOT_STARTED to stringResource(StringsR.string.library_not_started),
                ShelfFilter.COMPLETED to stringResource(StringsR.string.book_header_completed),
              ).forEach { (filter, label) ->
                ShelfChoice(label, model.filter == filter) {
                  model.filter = filter
                  model.dismiss()
                }
              }
            }
          }
        }
      }
    }
  }
  model.draft?.let { draft ->
    val allEntries = sections.flatMap { it.entries }.associateBy { it.itemId }
    ShelfOrderSheet(
      draft, organisation, allEntries, layout, columns, model.busy, model.error,
      onDismiss = model::dismiss, onSave = model::saveOrder, onMove = model::moveDraft,
    )
  }
}

@Composable
private fun ShelfOrderSheet(
  draft: ShelfOrderDraft,
  organisation: LibraryOrganisation,
  entries: Map<String, voice.features.bookOverview.series.LibraryEntry>,
  layout: BookOverviewLayoutMode,
  columns: Int,
  busy: Boolean,
  error: Int?,
  onDismiss: () -> Unit,
  onSave: () -> Unit,
  onMove: (String, Int) -> Unit,
) {
  val earlier = stringResource(StringsR.string.library_move_earlier)
  val later = stringResource(StringsR.string.library_move_later)
  val grid = rememberLazyGridState()
  val drag = rememberShelfDragState(grid) { from, to -> onMove(from, draft.ids.indexOf(to)) }
  var itemMenu by remember { mutableStateOf<String?>(null) }
  GlassSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    sheetGesturesEnabled = false,
    dragHandle = null,
  ) {
    BackHandler { onDismiss() }
    Column(Modifier.fillMaxHeight(.92f)) {
      Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(StringsR.string.dialog_cancel)) }
        Text(
          if (draft.shelfId ==
            null
          ) {
            stringResource(StringsR.string.library_reorder_shelves)
          } else {
            stringResource(StringsR.string.library_rearrange)
          },
          Modifier.weight(1f),
          style = MaterialTheme.typography.titleLarge,
        )
        TextButton(onClick = onSave, enabled = !busy) { Text(stringResource(StringsR.string.series_done_adding)) }
      }
      Text(
        stringResource(StringsR.string.library_reorder_hint),
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall,
      )
      error?.let { Text(stringResource(it), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error) }
      BoxWithConstraints(Modifier.weight(1f)) {
        val readableColumns = (maxWidth / (100.dp * LocalDensity.current.fontScale)).toInt().coerceAtLeast(1)
        LazyVerticalGrid(
          columns = GridCells.Fixed(
            if (draft.shelfId == null ||
              layout == BookOverviewLayoutMode.List
            ) {
              1
            } else {
              columns.coerceAtMost(readableColumns)
            },
          ),
          state = grid,
          modifier = Modifier.fillMaxHeight().testTag("shelf-reorder-grid"),
          contentPadding = PaddingValues(8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          itemsIndexed(draft.ids, key = { _, id -> id }) { index, id ->
            val moving = drag.dragged == id || drag.returning == id
            val positionLabel = stringResource(StringsR.string.series_position, index + 1, draft.ids.size)
            val itemTitle = entries[id]?.title ?: organisation.shelves.find { it.id == id }?.name.orEmpty()
            Box(
              Modifier.testTag("reorder:$id").then(if (moving) Modifier else Modifier.animateItem()).zIndex(if (moving) 1f else 0f)
                .graphicsLayer {
                  val offset = when (id) {
                    drag.dragged -> drag.offset
                    drag.returning -> drag.settle.value
                    else -> androidx.compose.ui.geometry.Offset.Zero
                  }
                  translationX = offset.x
                  translationY = offset.y
                  if (drag.dragged == id) {
                    scaleX = 1.035f
                    scaleY = 1.035f
                  }
                }
                .semantics {
                  contentDescription = itemTitle
                  stateDescription = positionLabel
                  customActions =
                    buildList {
                      if (!busy && index > 0) {
                        add(
                          CustomAccessibilityAction(earlier) {
                            onMove(id, index - 1)
                            true
                          },
                        )
                      }
                      if (!busy && index < draft.ids.lastIndex) {
                        add(
                          CustomAccessibilityAction(later) {
                            onMove(id, index + 1)
                            true
                          },
                        )
                      }
                    }
                }
                .pointerInput(id, busy) {
                  if (!busy) {
                    detectDragGesturesAfterLongPress(onDragStart = {
                      drag.start(id)
                    }, onDragEnd = drag::stop, onDragCancel = drag::stop) { change, delta ->
                      change.consume()
                      drag.drag(delta)
                    }
                  }
                },
            ) {
              if (draft.shelfId == null) {
                ListItem(
                  headlineContent = {
                    Text(organisation.shelves.find { it.id == id }?.name.orEmpty())
                  },
                  modifier = Modifier.clickable {
                    itemMenu =
                      id
                  },
                  trailingContent = { Icon(Icons.Outlined.MoreHoriz, null) },
                )
              } else {
                entries[id]?.let { entry ->
                  LibraryEntryTile(entry, layout, {
                    itemMenu = id
                  }, null, { _, _ ->
                    itemMenu = id
                  }, null, {}, null, null, null, false, emptySet(), {})
                }
              }
              DropdownMenu(itemMenu == id, onDismissRequest = { itemMenu = null }) {
                DropdownMenuItem(text = { Text(stringResource(StringsR.string.library_move_earlier)) }, enabled = index > 0, onClick = {
                  onMove(id, index - 1)
                  itemMenu =
                    null
                })
                DropdownMenuItem(text = {
                  Text(stringResource(StringsR.string.library_move_later))
                }, enabled = index < draft.ids.lastIndex, onClick = {
                  onMove(
                    id,
                    index + 1,
                  )
                  itemMenu = null
                })
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ShelfChoice(
  text: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val accent = libraryAccent()
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
      .background(if (selected) accent.copy(alpha = .11f) else Color.Transparent)
      .selectable(selected, role = Role.RadioButton, onClick = onClick)
      .heightIn(min = 50.dp).padding(horizontal = 14.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text, Modifier.weight(1f), fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    if (selected) Icon(Icons.Outlined.Check, null, Modifier.libraryAction(CircleShape).padding(4.dp).size(16.dp), tint = Color.White)
  }
}

private val ShelfSort.label: String @Composable get() = when (this) {
  ShelfSort.MANUAL -> stringResource(StringsR.string.library_my_order)
  ShelfSort.TITLE -> stringResource(StringsR.string.library_sort_title)
  ShelfSort.AUTHOR -> stringResource(StringsR.string.library_sort_author)
  ShelfSort.RECENTLY_ADDED -> stringResource(StringsR.string.library_recently_added)
  ShelfSort.SHORTEST -> stringResource(StringsR.string.library_sort_shortest)
  ShelfSort.LONGEST -> stringResource(StringsR.string.library_sort_longest)
}
