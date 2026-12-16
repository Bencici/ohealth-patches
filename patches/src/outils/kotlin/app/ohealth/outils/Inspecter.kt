package app.ohealth.outils

import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import java.io.File
import java.nio.ByteBuffer
import java.util.zip.ZipFile

/** Affiche le bytecode des classes dont le nom commence par un des préfixes donnés (diagnostic). */
fun main(arguments: Array<String>) {
    val apk = File(arguments[0])
    val prefixes = arguments.drop(1)
    ZipFile(apk).use { zip ->
        zip.entries().asSequence().filter { it.name.matches(Regex("classes\\d*\\.dex")) }.forEach { entree ->
            val dex = DexBackedDexFile(Opcodes.getDefault(), ByteBuffer.wrap(zip.getInputStream(entree).use { it.readBytes() }))
            dex.classes.filter { c -> prefixes.any { c.type.startsWith(it) } }.forEach { classe ->
                println("== ${entree.name} ${classe.type} extends ${classe.superclass}")
                classe.staticFields.forEach { println("  champ ${it.name}:${it.type} = ${it.initialValue}") }
                classe.methods.forEach { m ->
                    println("  methode ${m.name}${m.parameterTypes}${m.returnType} regs=${m.implementation?.registerCount}")
                    m.implementation?.instructions?.forEach { i ->
                        val ref = (i as? ReferenceInstruction)?.reference?.toString().orEmpty()
                        println("    ${i.opcode.name} ${ref.take(160)}")
                    }
                }
            }
        }
    }
}
