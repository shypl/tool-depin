package org.shypl.tool.depin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TestInjectAnnotations {
	
	@Test
	fun dependency_from_parameter_InjectName() {
		val name = stubNameUserId
		
		val injector = Injector {
			bindInstance(name, 42)
		}
		
		val user = injector.get<StubUserImpl>()
		
		assertEquals(42, user.id)
	}
	
	@Test
	fun bind_by_InjectBind_on_class() {
		val injector = Injector {}
		
		val a = injector.get<StubAutoBindReceiver>().a
		val b = injector.get<StubAutoBinded>()
		
		assertEquals(a, b)
	}
	
	@Test
	fun bind_by_InjectBind_on_property() {
		val injector = Injector {}
		
		val a = injector.get<StubWithAutoBindProperty>().user
		val b = injector.get<StubUser>()
		
		assertEquals(a, b)
	}
	
	@Test
	fun bind_by_InjectBind_on_interface() {
		val injector = Injector {}
		
		val a = injector.get<StubAutoBindedByInterface>()
		val b = injector.get<StubStorage>()
		
		assertEquals(a, b)
	}
	
	@Test
	fun delegate_by_InjectImplementation() {
		val injector = Injector {}
		
		val a = injector.get<StubAutoImplementation>()
		
		assertTrue(a is StubAutoImplementationImpl)
	}
	
	@Test
	fun proxyFactory_by_InjectProxyFactory_and_with_InjectImplementation_member() {
		val injector = Injector {}
		
		val f = injector.get<StubAutoFactory>()
		val a = f.createStorage()
		val b = f.createStorage()
		
		assertTrue(a is StubStorageImpl)
		assertNotEquals(a, b)
	}
	
	@Test
	fun proxyFactory_failed_on_wrong_member_parameters() {
		val injector = Injector {}
		
		assertFailsWith<InjectException> {
			injector.get<StubBadFactory>()
		}
	}
	
	@Test
	fun bind_by_InjectBind_on_interface_not_overrides_explicit_binding() {
		val storage = StubStorageImpl()
		val injector = Injector {
			bind<StubStorage>(storage)
		}
		
		injector.get<StubAutoBindedByInterface>()
		
		assertSame(storage, injector.get<StubStorage>())
	}
	
	@Test
	fun bind_by_InjectBind_on_property_not_overrides_explicit_binding() {
		val user = StubUserImpl(1)
		val injector = Injector {
			bind<StubUser>(user)
		}
		
		injector.get<StubWithAutoBindProperty>()
		
		assertSame(user, injector.get<StubUser>())
	}
	
	@Test
	fun proxyFactory_with_inherited_member() {
		val injector = Injector {}
		
		val f = injector.get<StubInheritedFactory>()
		
		assertTrue(f.createEmpty() is StubEmpty)
		assertTrue(f.createStorage() is StubStorageImpl)
	}
	
	@Test
	fun proxyFactory_with_object_member() {
		val injector = Injector {}
		
		assertSame(StubObject, injector.get<StubObjectFactory>().createObject())
	}
	
	@Test
	fun proxyFactory_with_covariant_override() {
		val injector = Injector {}
		
		val f: StubCovariantBaseFactory = injector.get<StubCovariantFactory>()
		
		assertTrue(f.create() is StubStorageImpl)
		assertEquals(3, injector.get<StubCovariantFactory>().create(3).id)
	}
	
	@Test
	fun fail_on_InjectImplementation_not_subtype() {
		val injector = Injector {}
		
		assertFailsWith<InjectException> {
			injector.get<StubWrongImplementation>()
		}
	}
	
	@Test
	fun proxyFactory_failed_on_InjectImplementation_member_not_subtype() {
		val injector = Injector {}
		
		assertFailsWith<InjectException> {
			injector.get<StubWrongImplementationFactory>()
		}
	}
	
	@Test
	fun fail_on_InjectBind_property_returns_null() {
		val injector = Injector {}
		
		injector.get<StubWithNullableBindProperty>()
		
		assertFailsWith<InjectException> {
			injector.get<StubStorage>()
		}
	}
	
	@Test
	fun proxyFactory_member_with_InjectImplementation_on_return_type() {
		val injector = Injector {}
		
		assertTrue(injector.get<StubImplementationFactory>().create() is StubAutoImplementationImpl)
	}
	
	@Test
	fun proxyFactory_member_result_binded_by_InjectBind() {
		val injector = Injector {}
		
		val a = injector.get<StubAutoBindedFactory>().create()
		
		assertSame(a, injector.get<StubAutoBinded>())
	}
	
	@Test
	fun bind_by_InjectBind_with_name_on_class_on_first_lookup() {
		val injector = Injector {}
		
		val a = injector.get<StubNamedAutoBinded>("named")
		val b = injector.get<StubNamedAutoBinded>("named")
		
		assertSame(a, b)
		assertSame(a, injector.get<StubNamedAutoBindedReceiver>().value)
	}
	
	@Test
	fun fail_on_InjectBind_function_with_parameters() {
		val injector = Injector {}
		
		assertFailsWith<InjectException> {
			injector.get<StubBindFunctionWithParameters>()
		}
	}
	
	@Test
	fun proxyFactory_member_returning_factory() {
		val injector = Injector {}
		
		val factory = injector.get<StubFactoryOfFactory>().createFactory()
		
		assertTrue(factory.createStorage() is StubStorageImpl)
	}
	
	@Test
	fun proxyFactory_member_returning_bound_factory() {
		val injector = Injector {
			bindFactory<StubUserFactory> { bind<StubUser, StubUserImpl>() }
		}
		
		val users = injector.get<StubOuterFactory>().users()
		
		assertSame(injector.get<StubUserFactory>(), users)
		assertEquals(7, users.createUser(7).id)
	}
	
	@Test
	fun proxyFactory_member_returning_bound_interface() {
		val storage = StubStorageImpl()
		val injector = Injector {
			bind<StubStorage>(storage)
		}
		
		assertSame(storage, injector.get<StubOuterFactory>().storage())
	}
	
	@Test
	fun bind_by_InjectBind_on_overridden_property() {
		val injector = Injector {}
		
		val config = injector.get<StubConfigImpl>()
		
		assertSame(config.configStorage, injector.get<StubStorage>())
	}
}