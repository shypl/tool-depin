package org.shypl.tool.depin.internal.bindings

import org.shypl.tool.depin.internal.Binding
import org.shypl.tool.depin.internal.InjectorImpl

internal abstract class InjectedBinding<T : Any>(
	protected val injector: InjectorImpl,
	private val key: Any,
) : Binding<T> {
	
	override fun get(): T {
		return injector.guardCircular(this) { provide() }
	}
	
	protected abstract fun provide(): T
	
	override fun toString(): String {
		return "binding '$key'"
	}
}
