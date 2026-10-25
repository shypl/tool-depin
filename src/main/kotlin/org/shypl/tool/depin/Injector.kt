package org.shypl.tool.depin

import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.KType

/**
 * Thread-safe. A singleton binding produces its instance once, under a lock of that binding only.
 * A circular dependency split between threads is reported by [InjectException] instead of a deadlock,
 * but a producer must not wait for another thread (e.g. `join`, `Future.get`) that requests the binding being produced:
 * such a deadlock is not detected.
 */
interface Injector {
	fun <T : Any> get(clazz: KClass<T>): T
	
	/**
	 * [type] must describe `T`. Its type arguments take part in the lookup:
	 * a binding of the exact type wins over one made by the [KClass]-based API for its erasure.
	 */
	fun <T : Any> get(type: KType): T
	
	fun <T : Any> get(name: NamedType<T>): T
	
	/**
	 * Always resolves an instance, ignoring nullability and the default value of [parameter]; see [getArguments].
	 */
	fun get(parameter: KParameter): Any
	
	/**
	 * Arguments for `callBy`: a parameter with nothing bound is left out when it is optional, so it takes its default value,
	 * and gets `null` when it is nullable.
	 */
	fun getArguments(parameters: List<KParameter>): Map<KParameter, Any?>
	
	companion object {
		operator fun invoke(strong: Boolean = true, init: Binder.() -> Unit): Injector {
			return Injection(init).build(strong)
		}
	}
}