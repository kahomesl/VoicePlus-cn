package voice.core.data.folders

@kotlinx.serialization.Serializable
public enum class FolderType {
  SingleFile,
  SingleFolder,
  Root,
  Author,
}
