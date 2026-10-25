package org.shypl.tool.depin.internal.bindings

import org.shypl.tool.depin.internal.InjectorImpl
import org.shypl.tool.depin.internal.TypeKey

internal class ReplaceBindingTyped<T : Any>(
	private val key: TypeKey,
	injector: InjectorImpl,
	provider: (InjectorImpl) -> T,
) : ReplaceBinding<T>(injector, key, provider) {
	override fun replace(binding: InstanceBinding<T>) {
		injector.registry.setBinding(key, binding)
	}
}