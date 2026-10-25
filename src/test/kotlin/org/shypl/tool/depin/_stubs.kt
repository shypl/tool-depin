@file:Suppress("UNUSED_PARAMETER", "unused")

package org.shypl.tool.depin

val stubNameEmpty = "empty".asNamedType<StubEmpty>()
val stubNameStorage = "storage".asNamedType<StubStorage>()
val stubNameFactory = "factory".asNamedType<StubUserFactory>()
val stubNameUserId = "userId".asNamedType<Int>()

annotation class StubClass
annotation class StubParameter

class StubNotInjectable

@Inject
class StubEmpty

@StubClass
interface StubStorage

@Inject
class StubStorageImpl : StubStorage

interface StubUser {
	val id: Int
}

@Inject
open class StubUserImpl(
	@Named("userId")
	override val id: Int
) : StubUser

@Inject
class StubUserSuper(val storage: StubStorage, id: Int, val empty: StubEmpty) : StubUserImpl(id)

@Inject
class StubUserBad(id: Int, val rank: Int) : StubUserImpl(id)

interface StubUserFactory {
	fun createUser(uid: Int): StubUser
	
	fun createSuperUser(id: Int): StubUserSuper
	
	fun createBabUser(id: Int, rank: Int): StubUserBad
	
	fun createBabUserTangled(rank: Int, id: Int): StubUserBad
	
	fun createBabUserStrange(idStrange: Int, rankStrange: Int): StubUserBad
}

interface StubUserManager {
	val storage: StubStorage
}

@Inject
class StubUserManagerImpl(@StubParameter override val storage: StubStorage) : StubUserManager

@Inject
class StubUserManagerWithNamedStorage(@Named override val storage: StubStorage) : StubUserManager

@Inject
@Bind
class StubAutoBinded

@Inject
class StubAutoBindReceiver(val a: StubAutoBinded)

@Inject
class StubWithAutoBindProperty {
	@Bind
	val user: StubUser = StubUserImpl(12)
}

@Inject
class StubAutoBindedByInterface : @Bind StubStorage

@Implementation(StubAutoImplementationImpl::class)
interface StubAutoImplementation

@Inject
class StubAutoImplementationImpl : StubAutoImplementation

@Factory
interface StubAutoFactory {
	@Implementation(StubStorageImpl::class)
	fun createStorage(): StubStorage
}

@Factory
interface StubBadFactory {
	fun createStorage(value: Int): StubEmpty
}

@Inject
class StubCircularA(b: StubCircularB)

@Implementation(StubCircularBImpl::class)
interface StubCircularB

@Inject
class StubCircularBImpl(c: StubCircularC)

@Inject
class StubCircularC(a: StubCircularA)

@Inject
class StubWithoutPrimaryConstructor {
	constructor(value: Int)
}

@Inject
object StubObject

@Inject
class StubSlow {
	init {
		Thread.sleep(100)
	}
}

@Inject
@Bind
class StubSlowAutoBinded {
	init {
		Thread.sleep(100)
	}
}

interface StubBaseFactory {
	fun createEmpty(): StubEmpty
}

@Factory
interface StubInheritedFactory : StubBaseFactory {
	fun createStorage(): StubStorageImpl
}

@Factory
interface StubObjectFactory {
	fun createObject(): StubObject
}


@Factory
interface StubSameReturnTypeFactory {
	fun createUser(id: Int): StubUser
	
	fun createAnotherUser(id: Int): StubUser
}

interface StubCovariantBaseFactory {
	fun create(): StubStorage
}

@Factory
interface StubCovariantFactory : StubCovariantBaseFactory {
	fun create(id: Int): StubUserImpl
	
	override fun create(): StubStorageImpl
}

@Implementation(StubEmpty::class)
interface StubWrongImplementation

@Factory
interface StubWrongImplementationFactory {
	@Implementation(StubEmpty::class)
	fun createStorage(): StubStorage
}

@Inject
class StubThrowing {
	init {
		throw IllegalStateException("stub")
	}
}

@Inject
class StubWithDefault(val empty: StubEmpty, val value: Int = 5)

@Inject
class StubWithNullable(val storage: StubStorage?)

@Factory
interface StubWithDefaultFactory {
	fun create(empty: StubEmpty): StubWithDefault
}

@Inject
abstract class StubAbstract

@Inject
sealed class StubSealed

@Inject
enum class StubEnum { A }

@Inject
class StubWithNullableBindProperty {
	@Bind
	val storage: StubStorage? = null
}

class StubInjectTarget {
	fun member(empty: StubEmpty): StubEmpty = empty
	
	fun withDefault(value: Int = 7): Int = value
	
	fun throwing(empty: StubEmpty): Nothing = throw IllegalStateException("stub")
}

fun stubTopLevel(empty: StubEmpty): StubEmpty = empty

fun StubInjectTarget.stubExtension(empty: StubEmpty): Pair<StubInjectTarget, StubEmpty> = this to empty

@Factory
interface StubSubtypeParameterFactory {
	fun createManager(storage: StubStorageImpl): StubUserManagerImpl
	
	fun createWithNullable(storage: StubStorage): StubWithNullable
}

@Inject
class StubNeedsInjector(val injector: Injector)

@Factory
interface StubImplementationFactory {
	fun create(): StubAutoImplementation
}

@Factory
interface StubAutoBindedFactory {
	fun create(): StubAutoBinded
}

@Inject
@Bind
class StubAutoBindedStorage : StubStorage

@Inject
class StubGenericConsumer(val strings: List<String>, val ints: List<Int>)

@Inject
class StubListConsumer(val strings: List<String>)

interface StubProvider<T> {
	fun provide(): T
}

@Inject
class StubStringProvider : @Bind StubProvider<String> {
	override fun provide(): String = "provided"
}

@Inject
class StubProviderConsumer(val provider: StubProvider<String>)

@Inject
@Bind("named")
class StubNamedAutoBinded

@Inject
class StubNamedAutoBindedReceiver(@Named("named") val value: StubNamedAutoBinded)

@Factory
interface StubFactoryWithDefault {
	fun createEmpty(): StubEmpty
	
	fun answer(): Int = 42
}

@Inject
class StubNeedsAny(val value: Any)

@Inject
class StubNeedsAnyWithDefault(val value: Any? = null)

@Inject
class StubTypeParameterHolder<T : StubStorage>(val storage: T)

@Inject
class StubBindFunctionWithParameters {
	@Bind
	fun storage(id: Int): StubStorage = StubStorageImpl()
}

@Inject
class StubNamedGenericConsumer(@Named("values") val strings: List<String>, @Named("values") val ints: List<Int>)

@Inject
class StubNullableArgumentConsumer(val strings: List<String?>)

@Factory
interface StubFactoryOfFactory {
	fun createFactory(): StubAutoFactory
}

open class StubProviderBase<T>(private val value: T) : @Bind StubProvider<T> {
	@Bind
	val inherited: T get() = value
	
	override fun provide(): T = value
}

@Inject
class StubDerivedProvider : StubProviderBase<String>("derived")

@Inject
class StubGenericProvider<T> : @Bind StubProvider<T> {
	override fun provide(): T = throw UnsupportedOperationException()
}

@Inject
class StubGenericHolder<T> {
	@Bind
	val list: List<T> = emptyList()
}

@Factory
interface StubOuterFactory {
	fun users(): StubUserFactory
	
	fun storage(): StubStorage
}

interface StubConfig {
	@Bind
	val configStorage: StubStorage
}

@Inject
class StubConfigImpl : StubConfig {
	override val configStorage: StubStorage = StubStorageImpl()
}

@Inject
class StubMutableListConsumer(val strings: MutableList<String>)


@Factory
interface StubProviderFactory {
	fun strings(): StubProvider<String>
}