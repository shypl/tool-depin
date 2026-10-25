package org.shypl.tool.depin.internal.bindings

import org.shypl.tool.depin.internal.InjectorImpl
import kotlin.reflect.KClass

internal class ImplementationBinding<T : Any>(
	injector: InjectorImpl,
	key: Any,
	private val target: KClass<out T>,
) : InjectedBinding<T>(injector, key) {
	/**
	 * A concrete target is made anew even if it has its own binding, so the supplier never returns a shared instance.
	 */
	override fun provide(): T {
		return if (target.java.isInterface || target.isAbstract) injector.get(target) else injector.make(target)
	}
}