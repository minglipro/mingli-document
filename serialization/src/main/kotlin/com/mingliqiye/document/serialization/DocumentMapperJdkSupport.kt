package com.mingliqiye.document.serialization

import java.lang.reflect.AccessibleObject
import java.lang.reflect.Method

/**
 * JDK 类型判定与访问性反射的跨 JDK 兼容工具。
 *
 * 本库字节码目标为 JDK 8，不能直接调用 Java 9+ 的 [AccessibleObject.trySetAccessible]；
 * 这里通过反射在 JDK 9+ 上使用该方法（不可访问时返回 `false` 而不是抛出
 * `InaccessibleObjectException`），在 JDK 8 上回退到 `setAccessible(true)`。
 */

private val JDK_TYPE_PREFIXES: Array<String> = arrayOf("java.", "javax.", "jakarta.")

private val trySetAccessibleMethod: Method? = try {
    AccessibleObject::class.java.getMethod("trySetAccessible")
} catch (_: NoSuchMethodException) {
    null
}

/**
 * 判断类型是否属于 JDK 自带类型（`java.` / `javax.` / `jakarta.` 前缀）。
 *
 * 这类类型在 Java 17+ 强封装下无法反射其内部字段，序列化时按标量 `toString()` 输出，
 * 避免 `InaccessibleObjectException`。
 *
 * @param type 待判断的类型
 * @return 属于 JDK 自带类型时返回 `true`
 */
internal fun isJdkScalarType(type: Class<*>): Boolean {
    val name = type.name
    return JDK_TYPE_PREFIXES.any { name.startsWith(it) }
}

/**
 * 尝试把反射成员设为可访问，失败时返回 `false` 而不抛异常。
 *
 * @return 设置成功返回 `true`
 */
internal fun AccessibleObject.trySetAccessibleCompat(): Boolean {
    val method = trySetAccessibleMethod
    if (method != null) {
        return try {
            method.invoke(this) as Boolean
        } catch (_: Throwable) {
            false
        }
    }
    return try {
        isAccessible = true
        true
    } catch (_: Throwable) {
        false
    }
}
