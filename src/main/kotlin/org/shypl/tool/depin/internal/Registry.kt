package org.shypl.tool.depin.internal

import org.shypl.tool.depin.InjectException
import org.shypl.tool.depin.Injector
import org.shypl.tool.depin.NamedType
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.KType
import kotlin.reflect.full.isSubclassOf
import kotlin.reflect.full.isSubtypeOf
import kotlin.reflect.full.withNullability
import kotlin.reflect.jvm.jvmErasure

internal class Registry {
	private val typeBindings = ConcurrentHashMap<TypeKey, Binding<*>>()
	private val nameBindings = ConcurrentHashMap<NamedType<*>, Binding<*>>()
	private val smartClassProducers = ConcurrentLinkedQueue<Injector.(KClass<*>) -> Any?>()
	private val smartParameterProducers = ConcurrentLinkedQueue<Injector.(KParameter) -> Any?>()
	private val produceObserversBefore = ConcurrentLinkedQueue<(KClass<*>) -> Unit>()
	private val produceObserversAfter = ConcurrentLinkedQueue<(KClass<*>, Any) -> Unit>()
	private val observedObjects = ConcurrentHashMap.newKeySet<Any>()
	
	
	fun hasBinding(key: TypeKey): Boolean {
		return typeBindings.containsKey(key)
	}
	
	fun hasBinding(name: NamedType<*>): Boolean {
		return nameBindings.containsKey(name)
	}
	
	fun setBinding(key: TypeKey, binding: Binding<*>) {
		typeBindings[key] = binding
	}
	
	fun setBinding(name: NamedType<*>, binding: Binding<*>) {
		nameBindings[name] = binding
	}
	
	fun addBinding(key: TypeKey, binding: Binding<*>): Boolean {
		return typeBindings.putIfAbsent(key, binding) == null
	}
	
	fun addBinding(name: NamedType<*>, binding: Binding<*>): Boolean {
		return nameBindings.putIfAbsent(name, binding) == null
	}
	
	fun addSmartProducerForClass(producer: Injector.(KClass<*>) -> Any?) {
		smartClassProducers.add(producer)
	}
	
	fun addSmartProducerForParameter(producer: Injector.(KParameter) -> Any?) {
		smartParameterProducers.add(producer)
	}
	
	fun addProduceObserver(observer: (KClass<*>) -> Unit) {
		produceObserversBefore.add(observer)
	}
	
	fun addProduceObserver(observer: (KClass<*>, Any) -> Unit) {
		produceObserversAfter.add(observer)
	}
	
	fun getBinding(key: TypeKey): Binding<*>? {
		return typeBindings[key]
	}
	
	@Suppress("UNCHECKED_CAST")
	fun <T : Any> getBinding(clazz: KClass<T>): Binding<T>? {
		return typeBindings[TypeKey.of(clazz)] as Binding<T>?
	}
	
	/**
	 * Exact match of [type] with its type arguments first, then the star-projected binding of its erasure.
	 */
	fun getBinding(type: KType): Binding<*>? {
		val key = TypeKey.of(type)
		return typeBindings[key]
			?: if (key.isStarProjected) null else typeBindings[TypeKey.of(type.jvmErasure)]
	}
	
	@Suppress("UNCHECKED_CAST")
	fun <T : Any> getBinding(name: NamedType<T>): Binding<T>? {
		return nameBindings[name] as Binding<T>?
	}
	
	/**
	 * Named bindings matching [name] take precedence over typed ones.
	 * A star-projected typed binding matches by erasure, others by subtyping of the full type.
	 * Throws [InjectException] when more than one distinct binding matches within a group.
	 */
	fun findBindingSimilar(name: String, type: KType): Binding<*>? {
		val target = type.withNullability(false)
		val erasure = type.jvmErasure
		
		return selectSingleSimilar(name, type, nameBindings.filterKeys { it.name == name && it.type.isSubclassOf(erasure) })
			?: selectSingleSimilar(name, type, typeBindings.filterKeys {
				it.type.isSubtypeOf(target) || (it.isStarProjected && it.erasure.isSubclassOf(erasure))
			})
	}
	
	private fun selectSingleSimilar(name: String, type: KType, candidates: Map<*, Binding<*>>): Binding<*>? {
		val bindings = candidates.values.distinct()
		if (bindings.size > 1) {
			throw InjectException(
				"Ambiguous similar bindings for parameter '$name:$type': " + candidates.keys.joinToString { "'$it'" }
			)
		}
		return bindings.firstOrNull()
	}
	
	fun trySmartProduce(injector: Injector, clazz: KClass<*>): Any? {
		for (producer in smartClassProducers) {
			producer(injector, clazz)?.let {
				return it
			}
		}
		return null
	}
	
	fun trySmartProduce(injector: Injector, parameter: KParameter): Any? {
		for (producer in smartParameterProducers) {
			producer(injector, parameter)?.let {
				return it
			}
		}
		return null
	}
	
	/**
	 * Returns `true` only the first time for the same object, so observers see an `object` declaration once.
	 */
	fun markObserved(obj: Any): Boolean {
		return observedObjects.add(obj)
	}
	
	fun observeProduceBefore(clazz: KClass<*>) {
		produceObserversBefore.forEach { it(clazz) }
	}
	
	fun observeProduceAfter(clazz: KClass<*>, obj: Any) {
		produceObserversAfter.forEach { it(clazz, obj) }
	}
}