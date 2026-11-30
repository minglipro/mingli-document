package com.mingliqiye.document.serialization

import com.mingliqiye.document.serialization.exception.DocumentSerializationException
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.function.BiConsumer
import java.util.function.Function

/**
 * Bean getter/setter 的 MethodHandle 工厂。
 *
 * 生成直接调用访问器；无法生成时返回 `null`，由调用方回退到反射。
 */
internal object BeanAccessorFactory {

    private val getterType: MethodType = MethodType.methodType(Any::class.java, Any::class.java)
    private val setterType: MethodType = MethodType.methodType(Void.TYPE, Any::class.java, Any::class.java)

    fun getter(method: Method): Function<Any, Any?>? {
        val handle = methodHandle(method) ?: return null
        return getterFromHandle(handle, method.name)
    }

    fun setter(method: Method): BiConsumer<Any, Any?>? {
        val handle = methodHandle(method) ?: return null
        return setterFromHandle(handle, method.name)
    }

    fun fieldGetter(field: Field): Function<Any, Any?>? {
        val handle = fieldHandle(field, setter = false) ?: return null
        return getterFromHandle(handle, field.name)
    }

    fun fieldSetter(field: Field): BiConsumer<Any, Any?>? {
        val handle = fieldHandle(field, setter = true) ?: return null
        return setterFromHandle(handle, field.name)
    }

    private fun methodHandle(method: Method): MethodHandle? = try {
        method.isAccessible = true
        MethodHandles.lookup().unreflect(method)
    } catch (_: Throwable) {
        null
    }

    private fun fieldHandle(field: Field, setter: Boolean): MethodHandle? = try {
        field.isAccessible = true
        val lookup = MethodHandles.lookup()
        if (setter) lookup.unreflectSetter(field) else lookup.unreflectGetter(field)
    } catch (_: Throwable) {
        null
    }

    private fun getterFromHandle(handle: MethodHandle, name: String): Function<Any, Any?>? = try {
        val adapted = handle.asType(getterType)
        Function { bean ->
            try {
                adapted.invoke(bean)
            } catch (e: Throwable) {
                throw DocumentSerializationException("Cannot invoke accessor $name", e)
            }
        }
    } catch (_: Throwable) {
        null
    }

    private fun setterFromHandle(handle: MethodHandle, name: String): BiConsumer<Any, Any?>? = try {
        val adapted = handle.asType(setterType)
        BiConsumer { bean, value ->
            try {
                adapted.invoke(bean, value)
            } catch (e: Throwable) {
                throw DocumentSerializationException("Cannot invoke accessor $name", e)
            }
        }
    } catch (_: Throwable) {
        null
    }
}
