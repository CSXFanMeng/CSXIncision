package csx.incision.interceptor

import csx.incision.core.OpPlayer
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.UUID
import org.objectweb.asm.Type

/** 两种 OP 变更分别核对 Bukkit 与 NMS 的覆盖。 */
internal enum class OpOperation(val label: String) {
    GRANT("授予"),
    REVOKE("撤销"),
}

/** 运行时解析出的 Bukkit 玩家方法，以及带身份读取器的 NMS 方法。 */
internal class OpTargets
private constructor(val bukkit: Set<Method>, val native: Map<Method, NativeTarget>) {

    internal class NativeTarget(val operation: OpOperation?, val readPlayer: (Any?) -> OpPlayer?)

    companion object {

        private val namedOperations =
            mapOf(
                "addOp" to OpOperation.GRANT,
                "op" to OpOperation.GRANT,
                "removeOp" to OpOperation.REVOKE,
                "deop" to OpOperation.REVOKE,
            )

        /** 从 CraftServer 的实际包位置和玩家列表类型定位 OP 变更入口。 */
        fun discover(serverClass: Class<*>): OpTargets {
            val craftPackage = serverClass.`package`.name
            val loader = serverClass.classLoader
            val offline = Class.forName("$craftPackage.CraftOfflinePlayer", false, loader)
            val online = Class.forName("$craftPackage.entity.CraftPlayer", false, loader)
            val bukkit =
                setOf(
                    offline.getMethod("setOp", Boolean::class.javaPrimitiveType),
                    online.getMethod("setOp", Boolean::class.javaPrimitiveType),
                )

            // CraftServer 的返回类型固定了当前核心实际使用的玩家列表及其父类。
            val playerList = serverClass.getMethod("getHandle").returnType
            val types =
                generateSequence(playerList) { it.superclass }
                    .takeWhile { it.name.startsWith("net.minecraft.") }
                    .toList()
            val owners = types.mapTo(hashSetOf(), Type::getInternalName)
            val calls =
                bukkit
                    .flatMap { OpSetterBytecode(it, owners).calls() }
                    .groupBy({ it.first }, { it.second })
            val native = linkedMapOf<Method, NativeTarget>()
            for (type in types) {
                for (method in type.declaredMethods) {
                    if (
                        method.returnType != Void.TYPE ||
                            Modifier.isAbstract(method.modifiers) ||
                            Modifier.isStatic(method.modifiers)
                    ) {
                        continue
                    }
                    val signature = method.name + Type.getMethodDescriptor(method)
                    if (method.name !in namedOperations && signature !in calls) continue
                    val identityType = method.parameterTypes.firstOrNull() ?: continue
                    val reader = playerReader(identityType) ?: continue
                    val operation =
                        namedOperations[method.name] ?: calls[signature]?.toSet()?.singleOrNull()
                    native[method] = NativeTarget(operation, reader)
                }
            }
            return OpTargets(bukkit, native)
        }

        /** 注册时解析 GameProfile 或 NameAndId 的公开访问器，调用时读取身份。 */
        private fun playerReader(type: Class<*>): ((Any?) -> OpPlayer?)? {
            if (type.name != "com.mojang.authlib.GameProfile" && type.simpleName != "NameAndId")
                return null
            val accessors =
                type.methods.filter { it.parameterCount == 0 && !Modifier.isStatic(it.modifiers) }
            val ids = accessors.filter { it.returnType == UUID::class.java }
            // 混淆环境下只在 UUID 访问器唯一时按返回类型定位。
            val id =
                ids.firstOrNull { it.name == "id" || it.name == "getId" }
                    ?: ids.singleOrNull()
                    ?: return null
            val names =
                accessors.filter { it.returnType == String::class.java && it.name != "toString" }
            val name =
                names.firstOrNull { it.name == "name" || it.name == "getName" }
                    ?: names.singleOrNull()
            return { value ->
                if (value == null) {
                    null
                } else {
                    runCatching {
                            val uuid = id.invoke(value) as? UUID ?: return@runCatching null
                            OpPlayer(uuid, name?.invoke(value) as? String)
                        }
                        .getOrNull()
                }
            }
        }
    }
}
