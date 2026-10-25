package org.shypl.tool.depin

import kotlin.reflect.full.primaryConstructor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

class TestInjectSimple {
	
	@Test
	fun fail_on_not_injectable() {
		val injector = Injector {}
		
		assertFailsWith<InjectException> {
			injector.get<StubNotInjectable>()
		}
	}
	
	@Test
	fun fail_on_no_dependency() {
		val injector = Injector {
			bind<StubUserManager, StubUserManagerImpl>()
		}
		
		assertFailsWith<InjectException> {
			injector.get<StubUserManager>()
		}
	}
	
	@Test
	fun dependency_from_delegated() {
		val injector = Injector {
			bind<StubUserManager, StubUserManagerImpl>()
			bind<StubStorage, StubStorageImpl>()
		}
		
		val userManager = injector.get<StubUserManager>()
		
		assertEquals(injector.get(), userManager.storage)
	}
	
	@Test
	fun dependency_from_instance() {
		val storage = StubStorageImpl()
		
		val injector = Injector {
			bind<StubUserManager, StubUserManagerImpl>()
			bind<StubStorage>(storage)
		}
		
		val userManager = injector.get<StubUserManager>()
		
		assertEquals(storage, userManager.storage)
	}
	
	@Test
	fun dependency_from_parameter_name() {
		val name = stubNameStorage
		
		val injector = Injector {
			bind<StubUserManager, StubUserManagerWithNamedStorage>()
			bindInstance(name, StubStorageImpl())
		}
		
		val userManager = injector.get<StubUserManager>()
		
		assertEquals(injector.get(name), userManager.storage)
	}
	
	@Test
	fun proxy_call_with_params_simple() {
		val injector = Injector {
			bindFactory<StubUserFactory> {
				bind<StubUser, StubUserImpl>()
			}
		}
		
		val factory = injector.get<StubUserFactory>()
		
		val user = factory.createUser(30)
		
		assertEquals(30, user.id)
	}
	
	@Test
	fun proxy_call_with_params_complex() {
		val injector = Injector {
			bindFactory<StubUserFactory> { bind<StubUser, StubUserImpl>() }
			bind<StubStorage, StubStorageImpl>()
			bind<StubEmpty, StubEmpty>()
		}
		
		val factory = injector.get<StubUserFactory>()
		
		val user = factory.createSuperUser(3)
		
		assertEquals(3, user.id)
		assertEquals(injector.get(), user.empty)
		assertEquals(injector.get(), user.storage)
	}
	
	@Test
	fun proxy_call_with_params_equal_types() {
		val injector = Injector {
			bindFactory<StubUserFactory> { bind<StubUser, StubUserImpl>() }
		}
		
		val factory = injector.get<StubUserFactory>()
		
		val user = factory.createBabUser(1, 2)
		
		assertEquals(1, user.id)
		assertEquals(2, user.rank)
	}
	
	@Test
	fun proxy_call_with_params_equal_types_strange() {
		val injector = Injector {
			bindFactory<StubUserFactory> { bind<StubUser, StubUserImpl>() }
		}
		
		val factory = injector.get<StubUserFactory>()
		
		val user = factory.createBabUserStrange(1, 2)
		
		assertEquals(1, user.id)
		assertEquals(2, user.rank)
	}
	
	@Test
	fun proxy_call_with_params_equal_types_tangled() {
		val injector = Injector {
			bindFactory<StubUserFactory> { bind<StubUser, StubUserImpl>() }
		}
		
		val factory = injector.get<StubUserFactory>()
		
		val user = factory.createBabUserTangled(2, 1)
		
		assertEquals(1, user.id)
		assertEquals(2, user.rank)
	}
	
	@Test
	fun fail_on_without_primary_constructor() {
		val injector = Injector {}
		
		assertFailsWith<InjectException> {
			injector.get<StubWithoutPrimaryConstructor>()
		}
	}
	
	@Test
	fun object_instance() {
		val injector = Injector {}
		
		assertSame(StubObject, injector.get<StubObject>())
	}
	
	@Test
	fun dependency_from_similar_type() {
		val storage = StubStorageImpl()
		
		val injector = Injector {
			bind(storage)
		}
		
		assertSame(storage, injector.get<StubUserManagerImpl>().storage)
	}
	
	@Test
	fun fail_on_ambiguous_similar_type() {
		val injector = Injector {
			bind(StubStorageImpl())
			bind(StubAutoBindedByInterface())
		}
		
		assertFailsWith<InjectException> {
			injector.get<StubUserManagerImpl>()
		}
	}
	
	@Test
	fun constructor_exception_not_wrapped() {
		val injector = Injector {}
		
		assertFailsWith<IllegalStateException> {
			injector.get<StubThrowing>()
		}
	}
	
	@Test
	fun default_value_when_not_bound() {
		val injector = Injector {}
		
		assertEquals(5, injector.get<StubWithDefault>().value)
	}
	
	@Test
	fun default_value_replaced_by_binding() {
		val injector = Injector {
			bind(42)
		}
		
		assertEquals(42, injector.get<StubWithDefault>().value)
	}
	
	@Test
	fun default_value_in_proxy_factory() {
		val injector = Injector {}
		
		assertEquals(5, injector.get<StubWithDefaultFactory>().create(StubEmpty()).value)
	}
	
	@Test
	fun nullable_when_not_bound() {
		val injector = Injector {}
		
		assertNull(injector.get<StubWithNullable>().storage)
	}
	
	@Test
	fun nullable_from_binding() {
		val storage = StubStorageImpl()
		val injector = Injector {
			bind<StubStorage>(storage)
		}
		
		assertSame(storage, injector.get<StubWithNullable>().storage)
	}
	
	@Test
	fun fail_on_abstract() {
		val injector = Injector {}
		
		assertFailsWith<InjectException> { injector.get<StubAbstract>() }
		assertFailsWith<InjectException> { injector.get<StubSealed>() }
		assertFailsWith<InjectException> { injector.get<StubEnum>() }
	}
	
	@Test
	fun proxy_call_with_params_subtype() {
		val injector = Injector {}
		val storage = StubStorageImpl()
		
		val factory = injector.get<StubSubtypeParameterFactory>()
		
		assertSame(storage, factory.createManager(storage).storage)
		assertSame(storage, factory.createWithNullable(storage).storage)
	}
	
	@Test
	fun arguments_for_parameters() {
		val injector = Injector {
			bind<StubEmpty, StubEmpty>()
		}
		
		val withDefault = injector.getArguments(StubWithDefault::class.primaryConstructor!!.parameters)
		val withNullable = injector.getArguments(StubWithNullable::class.primaryConstructor!!.parameters)
		
		assertEquals(listOf("empty"), withDefault.keys.map { it.name })
		assertSame(injector.get<StubEmpty>(), withDefault.values.single())
		assertEquals(mapOf<String?, Any?>("storage" to null), withNullable.mapKeys { it.key.name })
	}
	
	@Test
	fun injector_itself() {
		val injector = Injector {}
		
		assertSame(injector, injector.get<StubNeedsInjector>().injector)
		assertSame(injector, injector.get<Injector>())
	}
	
	@Test
	fun proxy_default_method_not_proxied() {
		val injector = Injector {}
		
		assertEquals(42, injector.get<StubFactoryWithDefault>().answer())
	}
	
	@Test
	fun fail_on_Any_without_binding() {
		val injector = Injector {}
		
		assertFailsWith<InjectException> {
			injector.get<StubNeedsAny>()
		}
	}
	
	@Test
	fun default_value_for_Any_without_binding() {
		val injector = Injector {}
		
		assertNull(injector.get<StubNeedsAnyWithDefault>().value)
	}
	
	@Test
	fun dependency_for_Any_from_single_binding() {
		val empty = StubEmpty()
		val injector = Injector {
			bind(empty)
		}
		
		assertSame(empty, injector.get<StubNeedsAny>().value)
	}
	
	@Test
	fun fail_on_arguments_for_instance_parameter() {
		val injector = Injector {}
		
		assertFailsWith<InjectException> {
			injector.getArguments(StubInjectTarget::member.parameters)
		}
	}
}