package voice.core.scanner

import androidx.core.net.toFile
import androidx.core.net.toUri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import voice.core.common.DispatcherProvider
import voice.core.data.BookId
import voice.core.data.ChapterId
import voice.core.data.folders.FolderType
import voice.core.data.folders.ImportDecisions
import voice.core.data.folders.OverlapAction
import voice.core.data.folders.bookFiles
import voice.core.data.repo.BookContentRepoImpl
import voice.core.data.repo.BookRepositoryImpl
import voice.core.data.repo.ChapterRepoImpl
import voice.core.data.repo.internals.AppDb
import voice.core.data.toUri
import voice.core.documentfile.CachedDocumentFile
import voice.core.documentfile.FileBasedDocumentFactory
import voice.core.documentfile.FileBasedDocumentFile
import java.io.Closeable
import java.io.File
import java.nio.file.Files
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class MediaScannerTest {

  @Test
  fun differentTreeGrantsMatchTheSameDocumentButNeverADifferentProvider() {
    val direct = "content://com.android.externalstorage.documents/document/primary%3ABooks%2FA%2F2.mp3".toUri()
    val parent = "content://com.android.externalstorage.documents/tree/primary%3ABooks/document/primary%3ABooks%2FA%2F2.mp3".toUri()
    val other = "content://another.provider/document/primary%3ABooks%2FA%2F2.mp3".toUri()
    parent.documentKey() shouldBe direct.documentKey()
    (other.documentKey() == direct.documentKey()) shouldBe false
  }

  @Test
  fun staleReviewCannotApproveAChangedFolder() = test {
    val book = folder("new")
    val oldFile = audioFile(book, "first.mp3")
    importFolder(FolderType.SingleFile, oldFile)
    configuredFolders.set(FolderType.SingleFolder, listOf(book.toUri()))
    scanConfigured()
    val before = review().pending.first().single()
    audioFile(book, "second.mp3")
    scanConfigured()
    val attempt = runCatching {
      review().importSelected(
        mapOf(before.id to FolderType.SingleFolder),
        resolutions = mapOf(before.id to OverlapAction.Link),
        reviewed = mapOf(before.id to before),
      )
    }
    attempt.isFailure shouldBe true
    decisions.data.first().approved shouldBe emptySet()
    bookMover.moves shouldBe emptyList()
    assertBookContents(BookContentView(oldFile, listOf(oldFile)))
  }

  @Test
  fun addingTheParentRequiresConsentAndMovesTheTrackOnlyOnce() = test {
    val book = folder("novel")
    audioFile(book, "1.mp3")
    val chapter = audioFile(book, "2.mp3")
    val original = BookId(chapter.toUri())
    val target = BookId(book.toUri())
    importFolder(FolderType.SingleFile, chapter)
    bookContentRepo.update(original) { it.copy(positionInChapter = 730, lastPlayedAt = Instant.ofEpochMilli(1_000)) }
    configuredFolders.set(FolderType.SingleFolder, listOf(book.toUri()))
    decisions.updateData { it.approveBooks(setOf(target.value)) }
    scanConfigured()
    val item = review().pending.first().single()
    item.overlap?.matched shouldBe 1
    item.overlap?.positionMs shouldBe 730
    bookContentRepo.get(target) shouldBe null
    bookMover.moves shouldBe emptyList()
    review().importSelected(
      mapOf(target.value to FolderType.SingleFolder),
      resolutions = mapOf(target.value to OverlapAction.Link),
    )
    scanConfigured()
    review().pending.first() shouldBe emptyList()
    bookContentRepo.get(target)!!.positionInChapter shouldBe 730
    bookContentRepo.get(target)!!.currentChapter shouldBe ChapterId(chapter.toUri())
    bookContentRepo.get(original)!!.isActive shouldBe false
    bookMover.moves.single().sameBook shouldBe original
  }

  @Test
  fun interruptedRelinkCanFinishWithoutResettingOrMovingTwice() = test {
    val root = folder("audiobooks")
    val old = audioFile(root, "before.mp3").also { it.writeText("same audio") }
    val after = File(root, "after.mp3")
    val oldId = BookId(old.toUri())
    val newId = BookId(after.toUri())
    importFolder(FolderType.Root, root)
    bookContentRepo.update(oldId) { it.copy(positionInChapter = 820, lastPlayedAt = Instant.ofEpochMilli(5_000)) }
    check(old.renameTo(after))
    scanConfigured()
    val item = review().pending.first().single()
    item.overlap?.moved shouldBe true
    decisions.data.first().missing.single().bookId shouldBe oldId.value
    bookMover.beforeMove = {
      error("Interrupted before moving history")
    }
    val result = runCatching {
      review().importSelected(
        mapOf(item.id to FolderType.SingleFile),
        resolutions = mapOf(item.id to OverlapAction.Link),
      )
    }
    result.isFailure shouldBe true
    bookContentRepo.get(oldId)!!.positionInChapter shouldBe 820
    val journal = decisions.data.first()
    bookMover.beforeMove = {}
    scanConfigured()
    bookContentRepo.get(newId)!!.positionInChapter shouldBe 820
    bookContentRepo.get(oldId)!!.isActive shouldBe false
    decisions.data.first().missing shouldBe emptyList()
    // Simulate a second restart after committing the transfer but before clearing the approval.
    decisions.updateData { journal }
    scanConfigured()
    bookContentRepo.get(newId)!!.positionInChapter shouldBe 820
    bookMover.moves.size shouldBe 1
  }

  @Test
  fun matchingNamesAndSizesNeverMergeTwoAvailableEditions() = test {
    val root = folder("versions")
    val a = File(root, "Narrator 1")
    val b = File(root, "Narrator 2")
    audioFile(a, "track.mp3").writeText("first")
    importFolder(FolderType.Root, root)
    bookContentRepo.update(BookId(a.toUri())) { it.copy(positionInChapter = 160, lastPlayedAt = Instant.ofEpochMilli(4_000)) }
    audioFile(b, "track.mp3").writeText("other")
    scanConfigured()
    val item = review().pending.first().single()
    item.overlap shouldBe null
    review().importSelected(mapOf(item.id to FolderType.SingleFolder))
    bookContentRepo.get(BookId(b.toUri()))!!.positionInChapter shouldBe 0
    bookMover.moves shouldBe emptyList()
  }

  @Test
  fun addingOnlyNewAudioDoesNotAbsorbTheOldTrackOnNextScan() = test {
    val book = folder("novel")
    val one = audioFile(book, "1.mp3")
    val two = audioFile(book, "2.mp3")
    importFolder(FolderType.SingleFile, one)
    configuredFolders.set(FolderType.SingleFolder, listOf(book.toUri()))
    scanConfigured()
    val item = review().pending.first().single()
    review().importSelected(
      mapOf(item.id to FolderType.SingleFolder),
      resolutions = mapOf(item.id to OverlapAction.NewTracks),
    )
    scanConfigured()
    assertBookContents(BookContentView(one, listOf(one)), BookContentView(book, listOf(two)))
    bookMover.moves shouldBe emptyList()
  }

  @Test
  fun temporaryLossOfTheCurrentChapterPreservesPlaybackAndReportsTheGap() = test {
    val book = folder("novel")
    audioFile(book, "1.mp3")
    val two = audioFile(book, "2.mp3")
    importFolder(FolderType.SingleFolder, book)
    val id = BookId(book.toUri())
    bookContentRepo.update(id) { it.copy(currentChapter = ChapterId(two.toUri()), positionInChapter = 640) }
    check(two.delete())
    scanConfigured()
    bookContentRepo.get(id)!!.positionInChapter shouldBe 640
    bookContentRepo.get(id)!!.currentChapter shouldBe ChapterId(two.toUri())
    decisions.data.first().missing.single().count shouldBe 1
    audioFile(book, "2.mp3")
    scanConfigured()
    decisions.data.first().missing shouldBe emptyList()
    bookContentRepo.get(id)!!.positionInChapter shouldBe 640
  }

  @Test
  fun singleFileDeletion() = test {
    val audiobookFolder = folder("audiobooks")

    val book1 = File(audiobookFolder, "book1")
    val book1Chapters = listOf(
      audioFile(book1, "1.mp3"),
      audioFile(book1, "2.mp3"),
      audioFile(book1, "10.mp3"),
    )

    importFolder(FolderType.Root, audiobookFolder)

    book1Chapters.first().delete()

    scan(FolderType.Root, audiobookFolder)

    assertBookContents(
      BookContentView(
        id = book1,
        chapters = book1Chapters.drop(1),
      ),
    )
  }

  @Test
  fun coldImportAnalyzesEachChapterOnce() = test {
    val audiobookFolder = folder("audiobooks")
    val book = File(audiobookFolder, "book")
    val chapter1 = audioFile(book, "1.mp3")
    val chapter2 = audioFile(book, "2.mp3")

    importFolder(FolderType.Root, audiobookFolder)

    coVerify(exactly = 1) {
      mediaAnalyzer.analyze(match { it.uri == chapter1.toUri() }).let { }
    }
    coVerify(exactly = 1) {
      mediaAnalyzer.analyze(match { it.uri == chapter2.toUri() }).let { }
    }
  }

  @Test
  fun metadataPreservedOnDeletion() = test {
    val audiobookFolder = folder("audiobooks")

    val book1 = File(audiobookFolder, "book1")
    val book1Id = BookId(book1.toUri())
    val book1Chapters = listOf(
      audioFile(book1, "1.mp3"),
      audioFile(book1, "2.mp3"),
      audioFile(book1, "10.mp3"),
    )

    importFolder(FolderType.Root, audiobookFolder)

    val contentWithPositionAtLastChapter =
      bookContentRepo.get(BookId(book1.toUri()))!!.copy(currentChapter = ChapterId(book1Chapters.last().toUri()))
    bookContentRepo.put(contentWithPositionAtLastChapter)

    book1Chapters.forEach { it.toUri().toFile().delete() }

    scan(FolderType.Root, audiobookFolder)

    audioFile(book1, "1.mp3")
    audioFile(book1, "2.mp3")
    audioFile(book1, "10.mp3")

    bookContentRepo.get(book1Id) shouldBe contentWithPositionAtLastChapter
  }

  @Test
  fun forceReParseReDerivesNamesPreservingPlayback() = test {
    val audiobookFolder = folder("audiobooks")

    val book1 = File(audiobookFolder, "book1")
    val book1Id = BookId(book1.toUri())
    audioFile(book1, "1.mp3")
    audioFile(book1, "2.mp3")

    importFolder(FolderType.Root, audiobookFolder)

    bookContentRepo.get(book1Id)!!.name shouldBe "Book Name"

    // Simulate user playback progress that must survive a re-parse.
    val played = bookContentRepo.get(book1Id)!!.copy(
      playbackSpeed = 1.5F,
      positionInChapter = 500L,
    )
    bookContentRepo.put(played)

    ignoreFileTags.value = true

    // A routine scan also repairs stale cached titles after upgrade or a missed settings scan.
    scan(FolderType.Root, audiobookFolder)
    bookContentRepo.get(book1Id)!!.name shouldBe "book1"

    scan(FolderType.Root, audiobookFolder, forceReParse = true)
    val updated = bookContentRepo.get(book1Id)!!
    updated.name shouldBe "book1"
    updated.author shouldBe "Author"
    updated.genre shouldBe "Genre"
    updated.narrator shouldBe "Narrator"
    updated.series shouldBe "Series"
    updated.part shouldBe "Part"
    updated.synopsis shouldBe "Embedded synopsis"
    chapterRepo.get(updated.currentChapter)!!.name shouldBe "Chapter"
    updated.playbackSpeed shouldBe 1.5F
    updated.positionInChapter shouldBe 500L
  }

  @Test
  fun legacyFileTitleBookRecoversTagsOnNextScanAndKeepsUserEdits() = test {
    val file = audioFile(folder("Library"), "River.mp3")
    val id = BookId(file.toUri())
    importFolder(FolderType.SingleFile, file)
    // Old filename mode never stored descriptive tags. A migrated row has no title-source marker.
    bookContentRepo.update(id) {
      it.copy(name = "My title", nameOverridden = true, author = null, synopsis = "", userSynopsis = "My notes", fileNameTitles = null)
    }
    ignoreFileTags.value = true
    scan(FolderType.SingleFile, file)
    val restored = bookContentRepo.get(id)!!
    restored.name shouldBe "My title"
    restored.author shouldBe "Author"
    restored.synopsis shouldBe "Embedded synopsis"
    restored.userSynopsis shouldBe "My notes"
    restored.fileNameTitles shouldBe true
    scan(FolderType.SingleFile, file)
    coVerify(exactly = 2) { mediaAnalyzer.analyze(any()).let { } }
  }

  @Test
  fun forceReParsePreservesAUserEditedBookTitle() = test {
    val audiobookFolder = folder("audiobooks")
    val book = File(audiobookFolder, "book1")
    val id = BookId(book.toUri())
    audioFile(book, "1.mp3")

    importFolder(FolderType.Root, audiobookFolder)
    bookContentRepo.put(bookContentRepo.get(id)!!.copy(name = "My title", nameOverridden = true))
    ignoreFileTags.value = true

    scan(FolderType.Root, audiobookFolder, forceReParse = true)

    bookContentRepo.get(id)!!.name shouldBe "My title"
  }

  @Test
  fun editedTitleAndCoverSurviveRemovalRestoreAndRescan() = test {
    val audiobookFolder = folder("audiobooks")
    val book = File(audiobookFolder, "book1")
    val id = BookId(book.toUri())
    audioFile(book, "1.mp3")
    importFolder(FolderType.Root, audiobookFolder)
    val played = bookContentRepo.get(id)!!.copy(playbackSpeed = 1.75F, positionInChapter = 321L)
    bookContentRepo.put(played)

    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val editor = BookEditDraftStore(bookRepo, context, mockk())
    editor.begin(id)
    editor.titleChanged("My edited title")
    val expectedCover = byteArrayOf(1, 2, 3, 4)
    val draftCover = File.createTempFile("edited-cover-", ".png", context.cacheDir).apply {
      writeBytes(expectedCover)
    }
    editor.stageCover(editor.draft.value!!.token, draftCover) shouldBe true
    editor.save() shouldBe true

    val edited = bookContentRepo.get(id)!!
    val savedCover = edited.cover!!
    try {
      edited.name shouldBe "My edited title"
      edited.nameOverridden shouldBe true
      savedCover.exists() shouldBe true
      savedCover.readBytes().toList() shouldBe expectedCover.toList()

      // Removing a book keeps its content row and excludes it from subsequent scans.
      excludedBooks.value = setOf(id.value)
      bookContentRepo.put(edited.copy(isActive = false))
      scan(FolderType.Root, audiobookFolder, forceReParse = true)
      bookContentRepo.get(id)!!.isActive shouldBe false

      // Restoring the same book reactivates that row before scanning it again.
      excludedBooks.value = emptySet()
      bookContentRepo.put(bookContentRepo.get(id)!!.copy(isActive = true))
      scan(FolderType.Root, audiobookFolder, forceReParse = true)

      val restored = bookContentRepo.get(id)!!
      restored.name shouldBe "My edited title"
      restored.nameOverridden shouldBe true
      restored.cover shouldBe savedCover
      restored.cover!!.exists() shouldBe true
      restored.cover!!.readBytes().toList() shouldBe expectedCover.toList()
      restored.playbackSpeed shouldBe played.playbackSpeed
      restored.currentChapter shouldBe played.currentChapter
      restored.positionInChapter shouldBe played.positionInChapter
    } finally {
      savedCover.delete()
    }
  }

  @Test
  fun editedTitleAndCoverSurviveFilesDisappearingAndReturning() = test {
    val audiobookFolder = folder("audiobooks")
    val editedBook = File(audiobookFolder, "edited")
    val otherBook = File(audiobookFolder, "other")
    val id = BookId(editedBook.toUri())
    audioFile(editedBook, "1.mp3")
    audioFile(otherBook, "1.mp3")
    importFolder(FolderType.Root, audiobookFolder)

    val expectedCover = byteArrayOf(5, 6, 7, 8)
    val cover = File.createTempFile("saved-cover-", ".png").apply { writeBytes(expectedCover) }
    try {
      val edited = bookContentRepo.get(id)!!.copy(
        name = "My edited title",
        nameOverridden = true,
        cover = cover,
      )
      bookContentRepo.put(edited)

      editedBook.deleteRecursively() shouldBe true
      scan(FolderType.Root, audiobookFolder)
      bookContentRepo.get(id) shouldBe edited

      audioFile(editedBook, "1.mp3")
      scan(FolderType.Root, audiobookFolder, forceReParse = true)

      val restored = bookContentRepo.get(id)!!
      restored.isActive shouldBe true
      restored.name shouldBe "My edited title"
      restored.nameOverridden shouldBe true
      restored.cover shouldBe cover
      restored.cover!!.exists() shouldBe true
      restored.cover!!.readBytes().toList() shouldBe expectedCover.toList()
    } finally {
      cover.delete()
    }
  }

  @Test
  fun forceReParseDoesNotOverwriteAnEditSavedWhileMetadataIsBeingRead() = test {
    val audiobookFolder = folder("audiobooks")
    val book = File(audiobookFolder, "book1")
    val id = BookId(book.toUri())
    audioFile(book, "1.mp3")
    importFolder(FolderType.Root, audiobookFolder)

    val analysisStarted = CompletableDeferred<Unit>()
    val finishAnalysis = CompletableDeferred<Unit>()
    coEvery { mediaAnalyzer.analyze(any()) } coAnswers {
      analysisStarted.complete(Unit)
      finishAnalysis.await()
      Metadata(
        duration = 1000L,
        artist = "Rescanned author",
        album = "Rescanned title",
        fileName = "Chapter",
        chapters = emptyList(),
        title = "Title",
        genre = "Genre",
        narrator = "Narrator",
        series = "Series",
        part = "Part",
      )
    }

    coroutineScope {
      val scanning = launch { scan(FolderType.Root, audiobookFolder, forceReParse = true) }
      analysisStarted.await()

      val context = ApplicationProvider.getApplicationContext<android.content.Context>()
      val editor = BookEditDraftStore(bookRepo, context, mockk())
      editor.begin(id)
      editor.titleChanged("Saved during scan")
      val expectedCover = byteArrayOf(4, 3, 2, 1)
      val draftCover = File.createTempFile("concurrent-edit-", ".png", context.cacheDir).apply {
        writeBytes(expectedCover)
      }
      editor.stageCover(editor.draft.value!!.token, draftCover) shouldBe true
      editor.save() shouldBe true
      val savedCover = bookContentRepo.get(id)!!.cover!!

      try {
        finishAnalysis.complete(Unit)
        scanning.join()

        val restored = bookContentRepo.get(id)!!
        restored.name shouldBe "Saved during scan"
        restored.nameOverridden shouldBe true
        restored.cover shouldBe savedCover
        restored.cover!!.readBytes().toList() shouldBe expectedCover.toList()
        restored.author shouldBe "Rescanned author"
      } finally {
        finishAnalysis.complete(Unit)
        scanning.cancel()
        savedCover.delete()
      }
    }
  }

  @Test
  fun forceReParseKeepsChapterAndPositionWhenFileTemporarilyUnreadable() = test {
    val audiobookFolder = folder("audiobooks")
    val book1 = File(audiobookFolder, "book1")
    val book1Id = BookId(book1.toUri())
    val chapter1 = audioFile(book1, "1.mp3")
    val chapter2 = audioFile(book1, "2.mp3")

    importFolder(FolderType.Root, audiobookFolder)

    // User is partway through chapter 2.
    val content = bookContentRepo.get(book1Id)!!.copy(
      currentChapter = ChapterId(chapter2.toUri()),
      positionInChapter = 1234L,
    )
    bookContentRepo.put(content)

    // Chapter 2's file is momentarily unreadable during a forced re-parse — it must be kept from
    // the cache, not dropped (which would shrink the book and reset the playback position).
    failToAnalyze(chapter2)
    scan(FolderType.Root, audiobookFolder, forceReParse = true)

    val updated = bookContentRepo.get(book1Id)!!
    updated.chapters.shouldContainExactlyInAnyOrder(
      ChapterId(chapter1.toUri()),
      ChapterId(chapter2.toUri()),
    )
    updated.currentChapter shouldBe ChapterId(chapter2.toUri())
    updated.positionInChapter shouldBe 1234L
  }

  @Test
  fun partialScanKeepsBooksUnderAFolderThatReturnedNoEntries() = test {
    val root1 = folder("audiobooks1")
    val book1 = File(root1, "book1")
    val chapter1 = audioFile(book1, "1.mp3")

    val root2 = folder("audiobooks2")
    val book2 = File(root2, "book2")
    val chapter2 = audioFile(book2, "1.mp3")

    importFolder(FolderType.Root, root1, root2)
    assertBookContents(
      BookContentView(book1, chapters = listOf(chapter1)),
      BookContentView(book2, chapters = listOf(chapter2)),
    )

    // root2 can't be listed. Its books must NOT be deactivated just because this single scan couldn't see them.
    val unlisted = object : CachedDocumentFile by FileBasedDocumentFile(root2) {
      override val children = emptyList<CachedDocumentFile>()
      override val childrenListed = false
    }
    scanner.scan(mapOf(FolderType.Root to listOf(FileBasedDocumentFile(root1), unlisted)))

    assertBookContents(
      BookContentView(book1, chapters = listOf(chapter1)),
      BookContentView(book2, chapters = listOf(chapter2)),
    )
  }

  @Test
  fun aBookMovedOutOfAFolderThatIsNowEmptyKeepsItsProgress() = test {
    val emptied = folder("EmptyLib")
    val other = folder("Lib")
    val before = File(emptied, "Golf Book")
    audioFile(before, "1.mp3").writeText("audio")
    importFolder(FolderType.Root, emptied, other)
    bookContentRepo.update(BookId(before.toUri())) { it.copy(positionInChapter = 4997, lastPlayedAt = Instant.ofEpochMilli(1_000)) }

    val after = File(other, "Golf Book")
    check(before.renameTo(after))
    importFolder(FolderType.Root, emptied, other)

    assertBookContents(BookContentView(after, chapters = listOf(File(after, "1.mp3"))))
    bookContentRepo.get(BookId(after.toUri()))!!.positionInChapter shouldBe 4997
  }

  @Test
  fun emptyScanKeepsExistingBooksActive() = test {
    val audiobookFolder = folder("audiobooks")
    val book1 = File(audiobookFolder, "book1")
    val chapter = audioFile(book1, "1.mp3")

    importFolder(FolderType.Root, audiobookFolder)
    assertBookContents(BookContentView(book1, chapters = listOf(chapter)))

    // A scan that finds nothing (e.g. a dropped folder permission) must NOT deactivate the library.
    val emptyFolder = folder("empty")
    scan(FolderType.Root, emptyFolder)

    assertBookContents(BookContentView(book1, chapters = listOf(chapter)))
  }

  @Test
  fun multipleRoots() = test {
    val audiobookFolder1 = folder("audiobooks1")

    val topFileBook = audioFile(parent = audiobookFolder1, "test.mp3")

    val book1 = File(audiobookFolder1, "book1")
    val book1Chapters = listOf(
      audioFile(book1, "1.mp3"),
      audioFile(book1, "2.mp3"),
      audioFile(book1, "10.mp3"),
    )

    val audiobookFolder2 = folder("audiobooks1")

    val book2 = File(audiobookFolder2, "book2")
    val book2Chapters = listOf(audioFile(book2, "1.mp3"))

    importFolder(FolderType.Root, audiobookFolder1, audiobookFolder2)

    assertBookContents(
      BookContentView(topFileBook, chapters = listOf(topFileBook)),
      BookContentView(book1, chapters = book1Chapters),
      BookContentView(book2, chapters = book2Chapters),
    )
  }

  @Test
  fun scanRoot() = test {
    val audiobookFolder = folder("audiobooks1")

    val topFileBook = audioFile(parent = audiobookFolder, "test.mp3")

    val book1 = File(audiobookFolder, "book1")
    val book1Chapters = listOf(
      audioFile(book1, "1.mp3"),
      audioFile(book1, "2.mp3"),
      audioFile(book1, "10.mp3"),
    )

    val book2 = File(audiobookFolder, "book2")
    val book2Chapters = listOf(
      audioFile(book2, "1.mp3"),
      audioFile(book2, "2.mp3"),
      audioFile(book2, "10.mp3"),
    )

    importFolder(FolderType.Root, audiobookFolder)

    assertBookContents(
      BookContentView(topFileBook, chapters = listOf(topFileBook)),
      BookContentView(book1, chapters = book1Chapters),
      BookContentView(book2, chapters = book2Chapters),
    )
  }

  @Test
  fun scanSingleFile() = test {
    val book = audioFile(parent = folder("audiobooks1"), "test.mp3")
    scan(FolderType.SingleFile, book)
    assertBookContents(
      BookContentView(book, chapters = listOf(book)),
    )
  }

  @Test
  fun scanSingleFolder() = test {
    val folder = folder("book")
    val book = audioFile(parent = folder, "test.mp3")
    importFolder(FolderType.SingleFolder, folder)
    assertBookContents(
      BookContentView(folder, chapters = listOf(book)),
    )
  }

  @Test
  fun scanAuthor() = test {
    val audioBooks = folder("audiobooks")

    val book1 = audioFile(parent = audioBooks, "test.mp3")

    val book2 = audioFile(parent = audioBooks, "author1/test.mp3")

    val book3 = File(audioBooks, "author1/book1")
    val book3Chapter1 = audioFile(parent = book3, "c1.mp3")
    val book3Chapter2 = audioFile(parent = book3, "c2.mp3")

    val book4 = File(audioBooks, "author1/book2")
    val book4Chapter1 = audioFile(book4, "a.mp3")

    importFolder(FolderType.Author, audioBooks)
    assertBookContents(
      BookContentView(book1, chapters = listOf(book1)),
      BookContentView(book2, chapters = listOf(book2)),
      BookContentView(book3, chapters = listOf(book3Chapter1, book3Chapter2)),
      BookContentView(book4, chapters = listOf(book4Chapter1)),
    )
  }

  @Test
  fun scanAuthorScansEachBookOnce() = test {
    val audioBooks = folder("audiobooks")

    audioFile(parent = audioBooks, "test.mp3")
    audioFile(parent = audioBooks, "author1/test.mp3")
    audioFile(parent = File(audioBooks, "author1/book1"), "c1.mp3")
    audioFile(parent = File(audioBooks, "author1/book1"), "c2.mp3")
    audioFile(parent = File(audioBooks, "author1/book2"), "a.mp3")

    importFolder(FolderType.Author, audioBooks)

    coVerify(exactly = 5) { mediaAnalyzer.analyze(any()).let { } }
    bookRepo.all().size shouldBe 4
  }

  @Test
  fun bookFolderLeftWithoutAudioFilesKeepsItsChapters() = test {
    val audiobookFolder = folder("audiobooks")
    val book = File(audiobookFolder, "book")
    val chapter = audioFile(book, "1.mp3")
    File(book, "cover.jpg").writeText("cover")
    importFolder(FolderType.Root, audiobookFolder)
    assertBookContents(BookContentView(book, chapters = listOf(chapter)))

    check(chapter.delete())
    scan(FolderType.Root, audiobookFolder)

    assertBookContents(BookContentView(book, chapters = listOf(chapter)))
  }

  @Test
  fun aRenamedBookKeepsWhatTheListenerBuiltUp() = test {
    val audiobooks = folder("audiobooks")
    val before = File(audiobooks, "Old name")
    listOf("1.mp3", "2.mp3").forEach { audioFile(before, it).writeText("audio of $it") }
    importFolder(FolderType.Root, audiobooks)
    val oldId = BookId(before.toUri())
    bookContentRepo.update(oldId) {
      it.copy(
        currentChapter = ChapterId(File(before, "2.mp3").toUri()),
        positionInChapter = 500,
        lastPlayedAt = Instant.ofEpochMilli(1_000),
        playbackSpeed = 1.5f,
        name = "A name I picked",
        nameOverridden = true,
        rating = 4,
        userSynopsis = "My own summary",
      )
    }

    val after = File(audiobooks, "New name")
    check(before.renameTo(after))
    importFolder(FolderType.Root, audiobooks)

    val newId = BookId(after.toUri())
    val moved = bookContentRepo.get(newId)!!
    moved.currentChapter shouldBe ChapterId(File(after, "2.mp3").toUri())
    moved.positionInChapter shouldBe 500
    moved.playbackSpeed shouldBe 1.5f
    moved.name shouldBe "A name I picked"
    moved.rating shouldBe 4
    moved.userSynopsis shouldBe "My own summary"
    bookContentRepo.get(oldId)!!.isActive shouldBe false
    bookMover.moves.single() shouldBe RecordingBookMover.Move(
      from = listOf(oldId),
      to = newId,
      chapters = listOf("1.mp3", "2.mp3").associate { ChapterId(File(before, it).toUri()) to ChapterId(File(after, it).toUri()) },
      sameBook = oldId,
      playedHere = listOf(oldId),
    )

    // the next scan finds nothing new to carry over
    scan(FolderType.Root, audiobooks)
    bookContentRepo.get(newId) shouldBe moved

    // the old book handed everything over, so its files showing up again elsewhere start fresh
    bookContentRepo.get(oldId)!!.let {
      it.lastPlayedAt shouldBe Instant.EPOCH
      it.nameOverridden shouldBe false
      it.rating shouldBe null
    }
  }

  @Test
  fun aFolderModeChangedAndBackKeepsTheBookTogether() = test {
    val audiobooks = folder("audiobooks")
    val shelf = File(audiobooks, "Shelf")
    val bookFolder = File(shelf, "Bravo Book")
    listOf("1.mp3", "2.mp3").forEach { audioFile(bookFolder, it).writeText("audio of $it") }
    importFolder(FolderType.Root, audiobooks)
    val rootId = BookId(shelf.toUri())
    bookContentRepo.update(rootId) {
      it.copy(
        currentChapter = ChapterId(File(bookFolder, "2.mp3").toUri()),
        positionInChapter = 2130,
        lastPlayedAt = Instant.ofEpochMilli(1_000),
        name = "A name I picked",
        nameOverridden = true,
      )
    }

    importFolder(FolderType.Author, audiobooks)
    val authorId = BookId(bookFolder.toUri())
    bookContentRepo.get(authorId)!!.let {
      it.positionInChapter shouldBe 2130
      it.name shouldBe "A name I picked"
    }
    bookMover.moves.last().sameBook shouldBe rootId
    bookContentRepo.update(authorId) { it.copy(positionInChapter = 6635, lastPlayedAt = Instant.ofEpochMilli(2_000)) }

    importFolder(FolderType.Root, audiobooks)
    bookContentRepo.get(rootId)!!.let {
      it.isActive shouldBe true
      it.positionInChapter shouldBe 6635
      it.name shouldBe "A name I picked"
    }
    bookMover.moves.last().sameBook shouldBe authorId
    bookContentRepo.get(authorId)!!.let {
      it.isActive shouldBe false
      it.lastPlayedAt shouldBe Instant.EPOCH
    }
  }

  @Test
  fun aCopyOfABookInTheLibraryStartsFresh() = test {
    val audiobooks = folder("audiobooks")
    val original = File(audiobooks, "Original")
    listOf("1.mp3", "2.mp3").forEach { audioFile(original, it).writeText("audio of $it") }
    importFolder(FolderType.Root, audiobooks)
    bookContentRepo.update(BookId(original.toUri())) { it.copy(positionInChapter = 500, lastPlayedAt = Instant.ofEpochMilli(1_000)) }

    val copy = File(audiobooks, "Copy")
    listOf("1.mp3", "2.mp3").forEach { audioFile(copy, it).writeText("audio of $it") }
    importFolder(FolderType.Root, audiobooks)

    bookContentRepo.get(BookId(copy.toUri()))!!.positionInChapter shouldBe 0
    bookMover.moves shouldBe emptyList()
  }

  @Test
  fun aCopyOfAMovedBookTakesNothingFromWhereItWasBefore() = test {
    val audiobooks = folder("audiobooks")
    val before = File(audiobooks, "Bravo")
    listOf("1.mp3", "2.mp3").forEach { audioFile(before, it).writeText("audio of $it") }
    importFolder(FolderType.Root, audiobooks)
    bookContentRepo.update(BookId(before.toUri())) { it.copy(positionInChapter = 500, lastPlayedAt = Instant.ofEpochMilli(1_000)) }
    val after = File(audiobooks, "Bravo Moved")
    check(before.renameTo(after))
    importFolder(FolderType.Root, audiobooks)
    bookMover.moves.size shouldBe 1

    val copy = File(audiobooks, "Copy")
    listOf("1.mp3", "2.mp3").forEach { audioFile(copy, it).writeText("audio of $it") }
    importFolder(FolderType.Root, audiobooks)

    bookMover.moves.size shouldBe 1
    bookContentRepo.get(BookId(copy.toUri()))!!.positionInChapter shouldBe 0
  }

  @Test
  fun aHiddenBookThatMovedDoesNotHandItsProgressOn() = test {
    val audiobooks = folder("audiobooks")
    val before = File(audiobooks, "Old name")
    listOf("1.mp3", "2.mp3").forEach { audioFile(before, it).writeText("audio of $it") }
    importFolder(FolderType.Root, audiobooks)
    bookContentRepo.update(BookId(before.toUri())) { it.copy(positionInChapter = 500, lastPlayedAt = Instant.ofEpochMilli(1_000)) }
    excludedBooks.value = setOf(BookId(before.toUri()).value)

    val after = File(audiobooks, "New name")
    check(before.renameTo(after))
    importFolder(FolderType.Root, audiobooks)

    bookContentRepo.get(BookId(after.toUri()))!!.positionInChapter shouldBe 0
    bookMover.moves shouldBe emptyList()
  }

  @Test
  fun aRescanUpdatesKnownBooksAndLeavesChoicesForReview() = test {
    val root = folder("library")
    val book = File(root, "Owned")
    val firstChapter = audioFile(book, "1.mp3")
    importFolder(FolderType.Root, root)
    val id = BookId(book.toUri())
    bookContentRepo.update(id) { it.copy(positionInChapter = 450L, name = "My title", nameOverridden = true) }

    val newChapter = audioFile(book, "2.mp3")
    val collection = File(root, "Collection")
    val first = audioFile(collection, "First.mp3")
    val second = audioFile(collection, "Second.mp3")
    val later = audioFile(root, "Later.mp3")
    val ignored = audioFile(root, "Ignore.mp3")
    scan(FolderType.Root, root)

    val review = review()
    val deferred = review.pending.first().map { it.id }.toSet()
    deferred shouldBe setOf(collection, later, ignored).map { it.toUri().toString() }.toSet()
    assertBookContents(BookContentView(book, listOf(firstChapter, newChapter)))
    bookContentRepo.get(id)!!.let {
      it.positionInChapter shouldBe 450L
      it.name shouldBe "My title"
    }
    coVerify(exactly = 0) { mediaAnalyzer.analyze(match { it.uri == later.toUri() || it.uri == first.toUri() }).let { } }

    review.ignore(setOf(ignored.toUri().toString()))
    review.importSelected(mapOf(collection.toUri().toString() to FolderType.Root))
    assertBookContents(
      BookContentView(book, listOf(firstChapter, newChapter)),
      BookContentView(first, listOf(first)),
      BookContentView(second, listOf(second)),
    )
    val third = audioFile(collection, "Third.mp3")
    scan(FolderType.Root, root)
    review().pending.first().map { it.id }.toSet() shouldBe setOf(later.toUri().toString(), third.toUri().toString())
    ignored.isFile shouldBe true
    review().importSelected(mapOf(third.toUri().toString() to FolderType.SingleFile))
    review().pending.first().map { it.id } shouldBe listOf(later.toUri().toString())
  }

  @Test
  fun mergingOnlySelectedLooseFilesPreservesOtherBooksAndDoesNotAbsorbNewFiles() = test {
    val root = folder("library")
    val owned = audioFile(root, "Owned.mp3")
    importFolder(FolderType.Root, root)
    val ownedId = BookId(owned.toUri())
    bookContentRepo.update(ownedId) { it.copy(name = "My title", nameOverridden = true, positionInChapter = 450L) }

    val last = audioFile(root, "10.mp3")
    val first = audioFile(root, "2.mp3")
    val deferred = audioFile(root, "3.mp3")
    scan(FolderType.Root, root)
    review().importSelected(
      listOf(last, first).associate { it.toUri().toString() to FolderType.SingleFile },
      mergeTitle = "Selected chapters",
    )
    val merged = bookContentRepo.all().single { it.name == "Selected chapters" }
    merged.chapters shouldBe listOf(ChapterId(first.toUri()), ChapterId(last.toUri()))
    review().pending.first().map { it.id } shouldBe listOf(deferred.toUri().toString())
    bookContentRepo.update(merged.id) { it.copy(currentChapter = it.chapters.last(), positionInChapter = 320L) }

    val later = audioFile(root, "4.mp3")
    scan(FolderType.Root, root)
    scan(FolderType.Root, root, forceReParse = true)
    review().pending.first().map { it.id }.toSet() shouldBe setOf(deferred, later).map { it.toUri().toString() }.toSet()
    val books = bookContentRepo.all().filter { it.isActive }
    books.size shouldBe 2
    books.single { it.id == ownedId }.let {
      it.name shouldBe "My title"
      it.positionInChapter shouldBe 450L
      it.chapters shouldBe listOf(ChapterId(owned.toUri()))
    }
    books.single { it.id == merged.id }.let {
      it.name shouldBe merged.name
      it.chapters shouldBe merged.chapters
      it.currentChapter shouldBe merged.chapters.last()
      it.positionInChapter shouldBe 320L
    }
  }

  @Test
  fun hidingAMergedBookKeepsItsChaptersOutOfDiscoveryUntilRestoredTogether() = test {
    val root = folder("library")
    val files = listOf(audioFile(root, "1.mp3"), audioFile(root, "2.mp3"))
    scan(FolderType.Root, root)
    review().importSelected(files.associate { it.toUri().toString() to FolderType.SingleFile }, mergeTitle = "Two chapters")
    val merged = bookContentRepo.all().single()

    excludedBooks.value = setOf(merged.id.value)
    bookContentRepo.put(merged.copy(isActive = false))
    scan(FolderType.Root, root)
    bookContentRepo.all().none { it.isActive } shouldBe true
    review().pending.first().isEmpty() shouldBe true

    excludedBooks.value = emptySet()
    bookContentRepo.put(merged)
    scan(FolderType.Root, root)
    val restored = bookContentRepo.all().single()
    restored.isActive shouldBe true
    restored.chapters shouldBe files.map { ChapterId(it.toUri()) }
    review().pending.first().isEmpty() shouldBe true
  }

  @Test
  fun folderChoicesAreIndependentOfTheLooseFileMergeInTheSameReview() = test {
    val root = folder("library")
    val collection = File(root, "Collection")
    val first = audioFile(collection, "First.mp3")
    val second = audioFile(collection, "Second.mp3")
    val novel = File(root, "Novel")
    val chapter = audioFile(novel, "1.mp3")
    val loose = listOf(audioFile(root, "A.mp3"), audioFile(root, "B.mp3"))
    scan(FolderType.Root, root)
    review().importSelected(
      loose.associate { it.toUri().toString() to FolderType.SingleFile } + mapOf(
        collection.toUri().toString() to FolderType.Root,
        novel.toUri().toString() to FolderType.SingleFolder,
      ),
      mergeTitle = "A and B",
    )
    review().pending.first().isEmpty() shouldBe true
    val nextChapter = audioFile(novel, "2.mp3")
    val third = audioFile(collection, "Third.mp3")
    scan(FolderType.Root, root)

    val books = bookContentRepo.all().filter { it.isActive }
    books.size shouldBe 4
    books.single { it.name == "A and B" }.chapters shouldBe loose.map { ChapterId(it.toUri()) }
    val novelChapters = books.single { it.id == BookId(novel.toUri()) }.chapters
    novelChapters shouldBe listOf(ChapterId(chapter.toUri()), ChapterId(nextChapter.toUri()))
    for (file in listOf(first, second)) {
      books.single { it.id == BookId(file.toUri()) }.chapters shouldBe listOf(ChapterId(file.toUri()))
    }
    review().pending.first().map { it.id } shouldBe listOf(third.toUri().toString())
  }

  @Test
  fun folderPreviewUsesTheRecommendedModeAndGuardsAgainstChanges() = test {
    val root = folder("library")
    val novel = File(root, "Novel")
    audioFile(novel, "01.mp3")
    audioFile(novel, "02.mp3")
    val collection = File(root, "Collection")
    audioFile(File(collection, "First"), "01.mp3")
    audioFile(File(collection, "Second"), "02.mp3")
    audioFile(File(collection, "Second"), "03.mp3")
    scan(FolderType.Root, root)
    val pending = review().pending.first().associateBy { it.name }
    pending.getValue("Novel").let {
      it.recommended shouldBe FolderType.SingleFolder
      it.countFor(it.recommended) shouldBe 1
      it.separateCount shouldBe 2
    }
    val item = pending.getValue("Collection")
    item.recommended shouldBe FolderType.Root
    item.separateCount shouldBe 2
    item.authorCount shouldBe 3
    audioFile(File(collection, "Third"), "04.mp3")
    val result = runCatching { review().importSelected(mapOf(item.id to FolderType.Root), expectedBooks = 2) }
    result.isFailure shouldBe true
    bookContentRepo.all().isEmpty() shouldBe true
    decisions.data.first().approved.isEmpty() shouldBe true
  }

  @Test
  fun incompleteMergeNeverCreatesAPartialBookOrLosesThePendingFiles() = test {
    val root = folder("library")
    val first = audioFile(root, "1.mp3")
    val last = audioFile(root, "2.mp3")
    scan(FolderType.Root, root)
    coEvery { mediaAnalyzer.analyze(match { it.uri == last.toUri() }) } returns null
    val choices = listOf(first, last).associate { it.toUri().toString() to FolderType.SingleFile }
    val result = runCatching { review().importSelected(choices, mergeTitle = "Story", expectedBooks = 1) }
    result.isFailure shouldBe true
    bookContentRepo.all().isEmpty() shouldBe true
    decisions.data.first().merged.isEmpty() shouldBe true
    review().pending.first().map { it.id }.toSet() shouldBe choices.keys
  }

  @Test
  fun removingARootDropsItsCandidatesAndRejectsStaleSelections() = test {
    val root = folder("library")
    val added = audioFile(root, "New.mp3")
    scan(FolderType.Root, root)
    val review = review()
    review.pending.first().size shouldBe 1
    configuredFolders.remove(root.toUri(), FolderType.Root)
    review.pending.first() shouldBe emptyList()
    review.importSelected(mapOf(added.toUri().toString() to FolderType.SingleFile))
    assertBookContents()
  }

  private fun test(test: suspend TestEnvironment.() -> Unit) {
    runTest {
      TestEnvironment().use { test(it) }
    }
  }

  private class TestEnvironment : Closeable {

    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDb::class.java)
      .allowMainThreadQueries()
      .build()
    val bookContentRepo = BookContentRepoImpl(db.bookContentDao())
    val chapterRepo = ChapterRepoImpl(db.chapterDao())
    val ignoreFileTags = MutableStateFlow(false)
    val excludedStore = MemoryDataStore(emptySet<String>())
    val excludedBooks = excludedStore.data
    val mediaAnalyzer = mockk<MediaAnalyzer>()

    // The scanner now gates activation on the LIVE folder set via AudiobookFolders.whileConfigured. These tests drive
    // scanner.scan(folders) with a literal folder map, so the fake simply mirrors that same set: every folder
    // passed to scan() is treated as currently-configured. (The remove-during-scan race — where this set diverges
    // from the snapshot mid-scan — is covered by ScanFolderRemovalRaceTest.)
    val configuredFolders = FakeManagedFolders()
    val bookMover = RecordingBookMover()
    val decisions = MemoryDataStore(ImportDecisions())
    val scanner = MediaScanner(
      contentRepo = bookContentRepo,
      chapterParser = ChapterParser(
        chapterRepo = chapterRepo,
        mediaAnalyzer = mediaAnalyzer,
      ),
      bookParser = BookParser(
        context = ApplicationProvider.getApplicationContext(),
        contentRepo = bookContentRepo,
        mediaAnalyzer = mediaAnalyzer,
        fileFactory = FileBasedDocumentFactory,
      ),
      deviceHasPermissionBug = mockk(),
      audiobookFolders = configuredFolders,
      excludedBooksStore = excludedStore,
      chapterRepo = chapterRepo,
      progressCarryOver = ProgressCarryOver(bookContentRepo, bookMover),
      titleSource = mockk { every { data } returns ignoreFileTags },
      importDecisions = decisions,
    )

    val bookRepo = BookRepositoryImpl(chapterRepo, bookContentRepo)

    private val root: File = Files.createTempDirectory(this::class.java.canonicalName!!).toFile()

    suspend fun scanConfigured() {
      scanner.scan(configuredFolders.all().first().mapValues { (_, files) -> files.map { it.documentFile } })
    }

    fun review(): ImportReview {
      val trigger = mockk<MediaScanTrigger>()
      coEvery { trigger.scanChangesAndAwait() } coAnswers {
        scanner.scan(configuredFolders.all().first().mapValues { (_, files) -> files.map { it.documentFile } })
        true
      }
      return ImportReview(
        decisions,
        configuredFolders,
        FileBasedDocumentFactory,
        DispatcherProvider(),
        trigger,
        excluded = mockk { every { data } returns excludedBooks },
      )
    }

    suspend fun importFolder(
      type: FolderType,
      vararg roots: File,
    ) {
      val books = roots.flatMap { root -> FileBasedDocumentFile(root).bookFiles(type).map { it.first.uri.toString() } }
      decisions.updateData { it.approveBooks(books.toSet()) }
      scan(type, *roots)
    }

    suspend fun scan(
      type: FolderType = FolderType.Root,
      vararg roots: File,
      forceReParse: Boolean = false,
    ) {
      configuredFolders.set(type, roots.map { it.toUri() })
      scanner.scan(mapOf(type to roots.map(::FileBasedDocumentFile)), forceReParse)
    }

    @IgnorableReturnValue
    fun audioFile(
      parent: File,
      name: String,
    ): File {
      check(name.endsWith(".mp3"))
      return File(parent, name)
        .also {
          it.parentFile?.mkdirs()
          check(it.createNewFile())
        }
        .also {
          coEvery { mediaAnalyzer.analyze(any()) } coAnswers {
            Metadata(
              duration = 1000L,
              artist = "Author",
              album = "Book Name",
              fileName = "Chapter",
              chapters = emptyList(),
              title = "Title",
              genre = "Genre",
              narrator = "Narrator",
              series = "Series",
              part = "Part",
              synopsis = "Embedded synopsis",
            )
          }
        }
    }

    fun folder(name: String): File {
      return File(root, name)
        .also { it.mkdirs() }
    }

    /** Make the analyzer return null for [file] only, simulating a transient read failure. */
    fun failToAnalyze(file: File) {
      coEvery { mediaAnalyzer.analyze(match { it.uri == file.toUri() }) } returns null
    }

    suspend fun assertBookContents(vararg expected: BookContentView) {
      bookRepo.all()
        .map {
          BookContentView(
            id = it.id.toUri().toFile(),
            chapters = it.content.chapters.map { chapter ->
              chapter.toUri().toFile()
            },
          )
        }
        .shouldContainExactlyInAnyOrder(expected.toList())
    }

    override fun close() {
      db.close()
      root.deleteRecursively()
    }
  }

  data class BookContentView(
    val id: File,
    val chapters: List<File>,
  )
}
