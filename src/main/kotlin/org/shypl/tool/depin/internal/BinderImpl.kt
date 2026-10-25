package org.shypl.tool.depin.internal

import org.shypl.tool.depin.Binder
import org.shypl.tool.depin.InjectException
import org.shypl.tool.depin.Injector
import org.shypl.tool.depin.NamedType
import org.shypl.tool.depin.internal.bindings.ImplementationBinding
import org.shypl.tool.depin.internal.bindings.InstanceBinding
import org.shypl.tool.depin.internal.bindings.ReplaceBindingNamed
import org.shypl.tool.depin.internal.bindings.ReplaceBindingTyped
import org.shypl.tool.depin.internal.bindings.SupplierBinding
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.KType
import kotlin.reflect.full.starProjectedType
import kotlin.reflect.jvm.jvmErasure

internal class BinderImpl(
	private val injector: InjectorImpl,
	private val strong: Boolean,
) : Binder {
	
	override fun <T : Any> bindInstance(clazz: KClass<T>, instance: T) {
		bindInstance(clazz.starProjectedType, instance)
	}
	
	override fun <T : Any> bind(clazz: KClass<T>, implementation: KClass<out T>) {
		bind(clazz.starProjectedType, implementation)
	}
	
	override fun <T : Any> bind(clazz: KClass<T>, producer: () -> T) {
		bind(clazz.starProjectedType, producer)
	}
	
	override fun <T : Any> bindInjected(clazz: KClass<T>, producer: Injector.() -> T) {
		bindInjected(clazz.starProjectedType, producer)
	}
	
	override fun <T : Any> bindSupplier(clazz: KClass<T>, implementation: KClass<out T>) {
		bindSupplier(clazz.starProjectedType, implementation)
	}
	
	override fun <T : Any> bindSupplier(clazz: KClass<T>, producer: () -> T) {
		bindSupplier(clazz.starProjectedType, producer)
	}
	
	override fun <T : Any> bindSupplierInjected(clazz: KClass<T>, function: Injector.() -> T) {
		bindSupplierInjected(clazz.starProjectedType, function)
	}
	
	
	override fun <T : Any> bindInstance(type: KType, instance: T) {
		val key = checked(type)
		injector.registry.setBinding(key, InstanceBinding(instance))
	}
	
	override fun <T : Any> bind(type: KType, implementation: KClass<out T>) {
		if (type.jvmErasure == implementation) {
			bind(type) { injector.make(implementation) }
		}
		else {
			bindInjected(type) { get(implementation) }
		}
	}
	
	override fun <T : Any> bind(type: KType, producer: () -> T) {
		bindInjected(type) { producer() }
	}
	
	override fun <T : Any> bindInjected(type: KType, producer: Injector.() -> T) {
		val key = checked(type)
		injector.registry.setBinding(key, ReplaceBindingTyped(key, injector, producer))
	}
	
	override fun <T : Any> bindSupplier(type: KType, implementation: KClass<out T>) {
		if (type.jvmErasure == implementation) {
			bindSupplier(type) { injector.make(implementation) }
		}
		else {
			val key = checked(type)
			injector.registry.setBinding(key, ImplementationBinding(injector, key, implementation))
		}
	}
	
	override fun <T : Any> bindSupplier(type: KType, producer: () -> T) {
		bindSupplierInjected(type) { producer() }
	}
	
	override fun <T : Any> bindSupplierInjected(type: KType, producer: Injector.() -> T) {
		val key = checked(type)
		injector.registry.setBinding(key, SupplierBinding(injector, key, producer))
	}
	
	
	override fun <T : Any> bindInstance(name: NamedType<T>, instance: T) {
		val key = checked(name)
		injector.registry.setBinding(key, InstanceBinding(instance))
	}
	
	override fun <T : Any> bind(name: NamedType<T>, implementation: KClass<out T>) {
		bindInjected(name) { get(implementation) }
	}
	
	override fun <T : Any> bind(name: NamedType<T>, producer: () -> T) {
		bindInjected(name) { producer() }
	}
	
	override fun <T : Any> bindInjected(name: NamedType<T>, producer: Injector.() -> T) {
		val key = checked(name)
		injector.registry.setBinding(key, ReplaceBindingNamed(key, injector, producer))
	}
	
	
	override fun <T : Any> bindSupplier(name: NamedType<T>, implementation: KClass<out T>) {
		val key = checked(name)
		injector.registry.setBinding(key, ImplementationBinding(injector, key, implementation))
	}
	
	override fun <T : Any> bindSupplier(name: NamedType<T>, producer: () -> T) {
		bindSupplierInjected(name) { producer() }
	}
	
	override fun <T : Any> bindSupplierInjected(name: NamedType<T>, producer: Injector.() -> T) {
		val key = checked(name)
		injector.registry.setBinding(key, SupplierBinding(injector, key, producer))
	}
	
	
	override fun <T : Any> bindFactory(clazz: KClass<T>, init: (Binder.FactoryBinder) -> Unit) {
		val key = checked(clazz.starProjectedType)
		injector.registry.setBinding(key, ReplaceBindingTyped(key, injector, createProxyFactory(clazz, init)))
	}
	
	override fun <T : Any> bindFactorySupplier(clazz: KClass<T>, init: (Binder.FactoryBinder) -> Unit) {
		val key = checked(clazz.starProjectedType)
		injector.registry.setBinding(key, SupplierBinding(injector, key, createProxyFactory(clazz, init)))
	}
	
	override fun <T : Any> bindFactory(name: NamedType<T>, clazz: KClass<out T>, init: (Binder.FactoryBinder) -> Unit) {
		val key = checked(name)
		injector.registry.setBinding(key, ReplaceBindingNamed(key, injector, createProxyFactory(clazz, init)))
	}
	
	override fun <T : Any> bindFactorySupplier(name: NamedType<T>, clazz: KClass<out T>, init: (Binder.FactoryBinder) -> Unit) {
		val key = checked(name)
		injector.registry.setBinding(key, SupplierBinding(injector, key, createProxyFactory(clazz, init)))
	}
	
	private fun <T : Any> createProxyFactory(factoryClass: KClass<T>, init: (Binder.FactoryBinder) -> Unit): (InjectorImpl) -> T {
		return ProxyFactoryBuilder(factoryClass).apply(init)::build
	}
	
	
	override fun addSmartProducerForClass(producer: (KClass<*>) -> Any?) {
		addSmartProducerForClassInjected { it -> producer(it) }
	}
	
	override fun addSmartProducerForClassInjected(producer: Injector.(KClass<*>) -> Any?) {
		injector.registry.addSmartProducerForClass(producer)
	}
	
	override fun addSmartProducerForParameter(producer: (KParameter) -> Any?) {
		addSmartProducerForParameterInjected { it -> producer(it) }
	}
	
	override fun addSmartProducerForParameterInjected(producer: Injector.(KParameter) -> Any?) {
		injector.registry.addSmartProducerForParameter(producer)
	}
	
	
	override fun addProduceObserverBefore(observer: (KClass<*>) -> Unit) {
		injector.registry.addProduceObserver(observer)
	}
	
	override fun addProduceObserverAfter(observer: (KClass<*>, Any) -> Unit) {
		injector.registry.addProduceObserver(observer)
	}
	
	private fun checked(type: KType): TypeKey {
		val key = TypeKey.of(type)
		if (strong && injector.registry.hasBinding(key)) {
			if (key == TypeKey.of(Injector::class)) {
				throw InjectException("Type '$key' is binded by the injector itself")
			}
			throw InjectException("Type '$key' is already binded")
		}
		return key
	}
	
	private fun checked(name: NamedType<*>): NameKey {
		val key = NameKey.of(name)
		if (strong && injector.registry.hasBinding(key)) {
			throw InjectException("Name '$name' is already binded")
		}
		return key
	}
}