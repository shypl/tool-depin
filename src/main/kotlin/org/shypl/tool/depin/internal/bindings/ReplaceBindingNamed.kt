package org.shypl.tool.depin.internal.bindings

import org.shypl.tool.depin.internal.InjectorImpl
import org.shypl.tool.depin.internal.NameKey

internal class ReplaceBindingNamed<T : Any>(
	private val key: NameKey,
	injector: InjectorImpl,
	producer: InjectorImpl.() -> T,
) : ReplaceBinding<T>(injector, key, producer) {
	override fun replace(binding: InstanceBinding<T>) {
		injector.registry.setBinding(key, binding)
	}
}
