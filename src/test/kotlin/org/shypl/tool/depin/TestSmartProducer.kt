package org.shypl.tool.depin

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TestSmartProducer {
	@Test
	fun for_class() {
		val injector = Injector {
			addSmartProducerForClass {
				return@addSmartProducerForClass if (it == StubStorage::class) StubStorageImpl() else null
			}
		}
		
		val a = injector.get<StubUserManagerImpl>().storage
		
		assertTrue(a is StubStorageImpl)
	}
	
	@Test
	fun for_parameter() {
		val injector = Injector {
			addSmartProducerForParameter {
				return@addSmartProducerForParameter if (it.name == "storage") StubStorageImpl() else null
			}
		}
		
		val a = injector.get<StubUserManagerImpl>().storage
		
		assertTrue(a is StubStorageImpl)
	}
	
	@Test
	fun for_annotated_class() {
		val injector = Injector {
			addSmartProducerForAnnotatedClass<StubClass> { _, _ ->
				StubStorageImpl()
			}
		}
		
		val a = injector.get<StubUserManagerImpl>().storage
		
		assertTrue(a is StubStorageImpl)
	}
	
	@Test
	fun for_annotated_parameter() {
		val injector = Injector {
			addSmartProducerForAnnotatedParameter<StubParameter>() { _, _ ->
				StubStorageImpl()
			}
		}
		
		val a = injector.get<StubUserManagerImpl>().storage
		
		assertTrue(a is StubStorageImpl)
	}
	
	@Test
	fun for_annotated_parameter_injected() {
		val storage = StubStorageImpl()
		val injector = Injector {
			bind(storage)
			addSmartProducerForAnnotatedParameterInject<StubParameter> { _, _ ->
				get<StubStorageImpl>()
			}
		}
		
		val a = injector.get<StubUserManagerImpl>().storage
		
		assertSame(storage, a)
	}
	
	@Test
	fun fail_on_class_producer_of_wrong_type() {
		val injector = Injector {
			addSmartProducerForClass { if (it == StubStorage::class) "not a storage" else null }
		}
		
		assertFailsWith<InjectException> {
			injector.get<StubUserManagerImpl>()
		}
	}
	
	@Test
	fun fail_on_parameter_producer_of_wrong_type() {
		val injector = Injector {
			addSmartProducerForParameter { if (it.name == "storage") 42 else null }
		}
		
		assertFailsWith<InjectException> {
			injector.get<StubUserManagerImpl>()
		}
	}
}