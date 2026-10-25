package org.shypl.tool.depin.internal

import org.shypl.tool.depin.Bind
import org.shypl.tool.depin.Factory
import org.shypl.tool.depin.Implementation
import org.shypl.tool.depin.InjectException
import org.shypl.tool.depin.Injector
import org.shypl.tool.depin.Named
import org.shypl.tool.depin.NamedType
import org.shypl.tool.depin.internal.bindings.InstanceBinding
import org.shypl.tool.depin.internal.bindings.MemberBinding
import org.shypl.tool.logging.Logging
import org.shypl.tool.logging.getLogger
import org.shypl.tool.logging.trace
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.KType
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.hasAnnotation
import kotlin.reflect.full.isSubclassOf
import kotlin.reflect.full.valueParameters
import kotlin.reflect.jvm.jvmErasure

internal class InjectorImpl : Injector {
	
	val registry = Registry()
	
	private val logger = Logging.getLogger<Injector>()
	private val producingStack = ProducingStack()
	
	/**
	 * Per-key locks for instances bound by `@Bind` on first production; see [makeUnbound] and [findNamedBinding].
	 */
	private val autoBindLocks = ConcurrentHashMap<Any, Any>()
	
	private val proxyFactoryBuilders = ConcurrentHashMap<KClass<*>, ProxyFactoryBuilder<*>>()
	
	init {
		registry.setBinding(TypeKey.of(Injector::class), InstanceBinding<Injector>(this))
	}
	
	override fun <T : Any> get(clazz: KClass<T>): T {
		logger.trace { "Getting '${clazz.qualifiedName}'" }
		
		val binding = registry.getBinding(clazz)
		
		return binding
			?.run { get() }
			?: makeUnbound(clazz)
	}
	
	override fun <T : Any> get(type: KType): T {
		logger.trace { "Getting '$type'" }
		
		@Suppress("UNCHECKED_CAST")
		return registry.getBinding(type)?.get() as T?
			?: makeUnbound(type.jvmErasure) as T
	}
	
	override fun <T : Any> get(name: NamedType<T>): T {
		logger.trace { "Getting '$name'" }
		
		val binding = findNamedBinding(name)
			?: throw InjectException("Binding for '$name' is not defined")
		
		return binding.get()
	}
	
	override fun get(parameter: KParameter): Any {
		return findParameterValue(parameter) ?: produceParameterValue(parameter)
	}
	
	override fun getArguments(parameters: List<KParameter>): Map<KParameter, Any?> {
		val arguments = HashMap<KParameter, Any?>()
		parameters.forEach { parameter ->
			val value = getArgument(parameter)
			if (value !== DefaultArgument) {
				arguments[parameter] = value
			}
		}
		return arguments
	}
	
	/**
	 * Like [get], but when nothing is bound for the parameter, an optional one gets [DefaultArgument]
	 * and a nullable one gets `null` instead of a newly produced instance.
	 */
	fun getArgument(parameter: KParameter): Any? {
		return findParameterValue(parameter) ?: when {
			parameter.isOptional            -> DefaultArgument
			parameter.type.isMarkedNullable -> null
			else                            -> produceParameterValue(parameter)
		}
	}
	
	private fun findParameterValue(parameter: KParameter): Any? {
		val name = parameter.name!!
		val type = parameter.type
		
		parameter.findAnnotation<Named>()?.let {
			val n = it.name.ifEmpty { name }
			logger.trace { "Supply parameter '$name:$type' by name '$n'" }
			return findNamedBinding(NamedType(type.jvmErasure, n))?.get()
		}
		
		registry.trySmartProduce(this, parameter)?.let {
			logger.trace { "Supplied parameter '$name:$type' from smart producer" }
			return it
		}
		
		logger.trace { "Supply parameter '$name:$type' from injector" }
		
		val binding = registry.getBinding(type)
		
		if (binding != null) {
			return binding.get()
		}
		
		return registry.findBindingSimilar(name, type)
			?.run {
				logger.trace { "Found parameter similar '$name:$type'" }
				get()
			}
	}
	
	private fun produceParameterValue(parameter: KParameter): Any {
		val type = parameter.type.jvmErasure
		
		parameter.findAnnotation<Named>()?.let {
			throw InjectException("Binding for '${NamedType(type, it.name.ifEmpty { parameter.name!! })}' is not defined")
		}
		
		return makeUnbound(type)
	}
	
	/**
	 * A class with `@Bind("name")` is made on the first lookup of that name, so it does not have to be requested by type first.
	 */
	private fun <T : Any> findNamedBinding(name: NamedType<T>): Binding<T>? {
		registry.getBinding(name)?.let { return it }
		
		if (name.type.findAnnotation<Bind>()?.name != name.name) {
			return null
		}
		
		return synchronized(autoBindLocks.computeIfAbsent(name) { Any() }) {
			registry.getBinding(name) ?: run {
				make(name.type)
				registry.getBinding(name)
			}
		}
	}
	
	/**
	 * A class with unnamed `@Bind` binds itself on production, so it is made under a lock of its key to be made once.
	 * Other classes, including ones with `@Bind("name")`, are made anew on every call.
	 */
	private fun <T : Any> makeUnbound(clazz: KClass<T>): T {
		if (clazz.findAnnotation<Bind>()?.name?.isEmpty() != true) {
			return make(clazz)
		}
		
		return synchronized(autoBindLocks.computeIfAbsent(TypeKey.of(clazz)) { Any() }) {
			registry.getBinding(clazz)?.get() ?: make(clazz)
		}
	}
	
	fun <T : Any> make(clazz: KClass<T>): T {
		return supple(clazz).also { bindProduced(clazz, it) }
	}
	
	private fun <T : Any> bindProduced(clazz: KClass<T>, obj: T) {
		val binding = InstanceBinding(obj)
		
		clazz.findAnnotation<Bind>()?.also {
			if (it.name.isEmpty()) {
				autoBind(registry.addBinding(TypeKey.of(clazz), binding)) { "Bind self '${clazz.qualifiedName}'" }
			}
			else {
				autoBind(registry.addBinding(NamedType(clazz, it.name), binding)) { "Bind self '${clazz.qualifiedName}' by name '${it.name}'" }
			}
		}
		
		clazz.getSupertypesWithAnnotation<Bind>().forEach {
			//TODO Bind by name
			autoBind(registry.addBinding(TypeKey.of(it), binding)) { "Bind self '${clazz.qualifiedName}' as '$it'" }
		}
		
		clazz.publicDeclaredMembers
			.filter { it.hasAnnotation<Bind>() }
			.forEach {
				val t = it.returnType
				val a = it.findAnnotation<Bind>()!!
				val b = MemberBinding<T>(obj, it)
				
				if (a.name.isEmpty()) {
					autoBind(registry.addBinding(TypeKey.of(t), b)) { "Bind member '${clazz.qualifiedName}::${it.name}' as '$t'" }
				}
				else {
					autoBind(registry.addBinding(NamedType(t.jvmErasure, a.name), b)) { "Bind member '${clazz.qualifiedName}::${it.name}' as '$t' by name '${a.name}'" }
				}
			}
	}
	
	private inline fun autoBind(added: Boolean, message: () -> String) {
		if (added) {
			logger.trace { message() }
		}
		else {
			logger.trace { message() + " skipped, binding already exists" }
		}
	}
	
	private fun <T : Any> supple(clazz: KClass<T>): T {
		
		clazz.findAnnotation<Implementation>()?.let {
			logger.trace { "Supply '${clazz.qualifiedName}' as delegate '${it.type.qualifiedName}'" }
			
			if (!it.type.isSubclassOf(clazz)) {
				throw InjectException("Implementation '${it.type}' of '$clazz' is not its subtype")
			}
			
			@Suppress("UNCHECKED_CAST")
			return get(it.type) as T
		}
		
		if (clazz.hasAnnotation<Factory>()) {
			logger.trace { "Supply '${clazz.qualifiedName}' as proxy factory" }
			@Suppress("UNCHECKED_CAST")
			val builder = proxyFactoryBuilders.computeIfAbsent(clazz) { ProxyFactoryBuilder(clazz) } as ProxyFactoryBuilder<T>
			return builder.build(this)
		}
		
		registry.trySmartProduce(this, clazz)?.let {
			logger.trace { "Supplied '${clazz.qualifiedName}' from smart producer" }
			@Suppress("UNCHECKED_CAST")
			return it as T
		}
		
		return produce(clazz)
	}
	
	fun <T : Any> produce(clazz: KClass<T>): T {
		return produce(clazz) {
			it.valueParameters.map(::getArgument)
		}
	}
	
	/**
	 * Produces [clazz] for a proxy factory member and applies its `@Bind` annotations like [make] does.
	 * Smart producers are not consulted, as they cannot receive the member arguments.
	 */
	fun <T : Any> makeForFactory(clazz: KClass<T>, argFactories: List<ProxyFactoryMemberArgument>, incomingArgs: Array<*>): T {
		return produce(clazz) { argFactories.map { it.invoke(this, incomingArgs) } }
			.also { bindProduced(clazz, it) }
	}
	
	private inline fun <T : Any> produce(clazz: KClass<T>, argsExtractor: (KFunction<T>) -> List<*>): T {
		logger.trace { "Produce '${clazz.qualifiedName}'" }
		
		clazz.checkClassInjectable()
		
		clazz.objectInstance?.let {
			if (registry.markObserved(it)) {
				registry.observeProduceBefore(clazz)
				registry.observeProduceAfter(clazz, it)
			}
			return it
		}
		
		return guardCircular(clazz) {
			val constructor = clazz.extractPrimaryConstructor()
			val args = HashMap<KParameter, Any?>()
			constructor.valueParameters.zip(argsExtractor(constructor)).forEach { (parameter, value) ->
				if (value !== DefaultArgument) {
					args[parameter] = value
				}
			}
			
			registry.observeProduceBefore(clazz)
			
			val obj = constructor.callByUnwrapped(args)
			
			registry.observeProduceAfter(clazz, obj)
			
			obj
		}
	}
	
	/**
	 * Runs [block] with [entry] (a produced class or a binding) on the per-thread producing stack,
	 * throwing [InjectException] if [entry] is already there.
	 */
	inline fun <R> guardCircular(entry: Any, block: () -> R): R {
		val circular = producingStack.contains(entry)
		producingStack.add(entry)
		
		try {
			if (circular) {
				throw InjectException("Circular dependency:\n" + producingStack.joinToString("\n") { " - $it" })
			}
			
			return block()
		}
		finally {
			producingStack.remove()
		}
	}
}