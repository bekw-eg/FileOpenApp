package app.fileopen

val types=mapOf(
    "pdf" to "application/pdf",
    "doc" to "application/msword",
    "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "xls" to "application/vnd.ms-excel",
    "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "ppt" to "application/vnd.ms-powerpoint",
    "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    "txt" to "text/plain",
    "jpg" to "image/jpeg",
    "jpeg" to "image/jpeg",
    "png" to "image/png",
    "webp" to "image/webp"
)
val categories=listOf("Все","PDF","Word","Excel","PowerPoint","Текст","Фото")
fun kind(name:String)=when(name.substringAfterLast('.', "").lowercase()){
    "pdf" -> 1
    "doc","docx" -> 2
    "xls","xlsx" -> 3
    "ppt","pptx" -> 4
    "txt" -> 5
    "jpeg","jpg","png","webp" -> 6
    else -> 0
}
fun selectFiles(files:List<Doc>,query:String,filter:Int,order:Int)=files.filter {
    it.name.contains(query.trim(),true) && (it.folder || filter==0 || kind(it.name)==filter)
}.sortedWith(compareByDescending<Doc>{ it.folder }.then(when(order){
    1 -> compareBy { it.name.lowercase() }
    2 -> compareByDescending { it.size }
    else -> compareByDescending { it.time }
}))

