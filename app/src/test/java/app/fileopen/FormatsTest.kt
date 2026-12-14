package app.fileopen

import org.junit.Assert.*
import org.junit.Test

class FormatsTest {
    private val files=listOf(Doc("1","План.DOCX",500,1),Doc("2","Фото.png",100,2),
        Doc("3","заметки.txt",300,3),Doc("4","Архив",-1,folder=true))

    @Test fun knownFormats() {
        types.keys.forEach { assertTrue(kind("a.b."+it.uppercase()) in 1..6) }
        assertEquals(0,kind("report.pdf.exe"))
        assertEquals(0,kind("pdf"))
    }
    @Test fun filterWithRussianQuery() {
        assertEquals(listOf(files[0]),selectFiles(files," плАН ",2,0))
        assertTrue(selectFiles(files,"план",4,0).isEmpty())
    }
    @Test fun foldersStayAccessible() {
        assertEquals(listOf(files[3],files[1]),selectFiles(files,"",6,0))
    }
    @Test fun orderBySizeAndRecency(){
        assertEquals(listOf("4","1","3","2"),selectFiles(files,"",0,2).map{it.uri})
        assertEquals(listOf("4","3","2","1"),selectFiles(files,"",0,0).map{it.uri})
    }
}
