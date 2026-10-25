package org.shypl.tool.depin

import org.shypl.tool.depin.internal.callByUnwrapped
import kotlin.reflect.KCallable
import kotlin.reflect.KClass
import kotlin.reflect.full.extensionReceiverParameter
import kotlin.reflect.full.instanceParameter
import kotlin.reflect.full.valueParameters
import kotlin.reflect.typeOf

/**
 * A non-generic type is looked up by its class, avoiding the cost of `typeOf`.
 */
inline fun <reified T : Any> Injector.get(): T {
	return if (T::class.typeParameters.isEmpty()) get(T::class) else get(typeOf<T>())
}

inline fun <reified T : Any> Injector.get(name: String): T {
	return get(T::class, name)
}

fun <T : Any> Injector.get(type: KClass<T>, name: String): T {
	return get(NamedType(type, name))
}

/**
 * The returned function passes `target` as the instance or extension receiver of [callable];
 * for a callable without a receiver (a top-level function, a bound reference) `target` is ignored.
 */
fun <T> Injector.inject(callable: KCallable<T>): (target: Any) -> T {
	val receiver = callable.instanceParameter ?: callable.extensionReceiverParameter
	return { target ->
		val args = getArguments(callable.valueParameters).toMutableMap()
		receiver?.let { args[it] = target }
		callable.callByUnwrapped(args)
	}
}