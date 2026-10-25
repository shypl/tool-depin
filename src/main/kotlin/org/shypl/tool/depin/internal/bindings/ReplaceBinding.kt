package org.shypl.tool.depin.internal.bindings

import org.shypl.tool.depin.internal.InjectorImpl
import org.shypl.tool.depin.internal.KeyLocks

internal abstract class ReplaceBinding<T : Any>(
	injector: InjectorImpl,
	key: Any,
	provider: (InjectorImpl) -> T,
) : SupplierBinding<T>(injector, key, provider) {
	
	@Volatile
	private var instance: T? = null
	
	/**
	 * Locks only this binding, so threads creating other instances are not blocked.
	 * A cycle on one thread is reported by the circular dependency check, a cycle between threads by [KeyLocks].
	 */
	override fun get(): T {
		instance?.let { return it }
		
		return injector.locks.withLock(this) {
			instance ?: super.get().also {
				instance = it
				replace(InstanceBinding(it))
			}
		}
	}
	
	abstract fun replace(binding: InstanceBinding<T>)
}