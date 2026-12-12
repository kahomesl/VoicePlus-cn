package voice.features.bookOverview.deleteBook

import android.net.Uri
import android.provider.DocumentsContract
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import voice.core.data.BookContent
import voice.core.data.BookId
import voice.core.data.ChapterId
import voice.features.bookOverview.book
import voice.features.bookOverview.chapter

@RunWith(RobolectricTestRunner::class)
class ExclusiveAudioFilesTest {
  private fun document(
    tree: String,
    file: String,
  ): Uri = DocumentsContract.buildDocumentUriUsingTree(
    DocumentsContract.buildTreeDocumentUri("com.android.externalstorage.documents", tree),
    file,
  )

  private fun content(
    id: String,
    vararg files: Uri,
  ): BookContent = book(chapters = files.map { chapter(id = ChapterId(it)) }).content.copy(id = BookId(id))

  @Test fun `nested books keep shared audio across different grants even when hidden`() {
    val parentFile = document("primary:Books", "primary:Books/part1.mp3")
    val nestedFile = document("primary:Books", "primary:Books/nested/part2.mp3")
    val nestedAlias = document("primary:Books/nested", "primary:Books/nested/part2.mp3")
    val parent = content("parent", parentFile, nestedFile)
    val nested = content("nested", nestedAlias).copy(isActive = false)

    exclusiveAudioFiles(listOf(parent, nested), setOf(parent.id)) shouldBe listOf(parentFile)
    exclusiveAudioFiles(listOf(parent, nested), setOf(parent.id, nested.id)) shouldBe listOf(parentFile, nestedFile)
  }
}
