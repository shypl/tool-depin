package org.shypl.tool.depin.internal.bindings

import org.shypl.tool.depin.internal.InjectorImpl

internal abstract class ReplaceBinding<T : Any>(
	injector: InjectorImpl,
	key: Any,
	provider: (InjectorImpl) -> T,
) : SupplierBinding<T>(injector, key, provider) {
	
	@Volatile
	private var instance: T? = null
	
	/**
	 * Locks only this binding: threads creating other instances are not blocked,
	 * and a cycle on one thread is reported by the circular dependency check, as the lock is reentrant.
	 */
	override fun get(): T {
		instance?.let { return it }
		
		return synchronized(this) {
			instance ?: super.get().also {
				instance = it
				replace(InstanceBinding(it))
			}
		}
	}
	
	abstract fun replace(binding: InstanceBinding<T>)
}