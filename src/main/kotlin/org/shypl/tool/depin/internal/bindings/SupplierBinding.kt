package org.shypl.tool.depin.internal.bindings

import org.shypl.tool.depin.internal.InjectorImpl

internal open class SupplierBinding<T : Any>(
	injector: InjectorImpl,
	key: Any,
	private val supplier: (InjectorImpl) -> T,
) : InjectedBinding<T>(injector, key) {
	override fun provide(): T {
		return supplier.invoke(injector)
	}
}