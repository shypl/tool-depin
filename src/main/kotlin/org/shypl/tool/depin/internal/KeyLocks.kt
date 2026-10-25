package org.shypl.tool.depin.internal

import org.shypl.tool.depin.InjectException
import java.util.concurrent.locks.Condition
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Reentrant locks by key. A thread that is about to wait for a lock held by a thread that waits, directly or transitively,
 * for a lock of the first one gets [InjectException] instead of a deadlock: such a wait is a circular dependency split between threads.
 * Waits outside these locks (`join`, `Future.get`, other monitors) are invisible here, so deadlocks through them are not detected.
 */
internal class KeyLocks {
	
	/**
	 * Waiters of the key wait on [released] of its current owner; it is signalled when the owner releases the key.
	 */
	private inner class Owner(val thread: Thread) {
		var holds = 1
		val released: Condition = mutex.newCondition()
	}
	
	private val mutex = ReentrantLock()
	private val owners = HashMap<Any, Owner>()
	private val waits = HashMap<Thread, Any>()
	
	inline fun <R> withLock(key: Any, block: () -> R): R {
		lock(key)
		try {
			return block()
		}
		finally {
			unlock(key)
		}
	}
	
	fun lock(key: Any) {
		val current = Thread.currentThread()
		
		mutex.withLock {
			while (true) {
				val owner = owners[key]
				
				if (owner == null) {
					owners[key] = Owner(current)
					return
				}
				
				if (owner.thread === current) {
					owner.holds++
					return
				}
				
				checkCycle(key, owner.thread, current)
				
				waits[current] = key
				try {
					owner.released.await()
				}
				finally {
					waits.remove(current)
				}
			}
		}
	}
	
	fun unlock(key: Any) {
		mutex.withLock {
			val owner = owners.getValue(key)
			if (--owner.holds == 0) {
				owners.remove(key)
				owner.released.signalAll()
			}
		}
	}
	
	private fun checkCycle(key: Any, owner: Thread, current: Thread) {
		val chain = mutableListOf(key)
		var thread = owner
		
		while (chain.size <= waits.size + 1) {
			val waited = waits[thread] ?: return
			chain.add(waited)
			
			val next = owners[waited]?.thread ?: return
			if (next === current) {
				throw InjectException("Circular dependency between threads:\n" + chain.joinToString("\n") { " - $it" })
			}
			thread = next
		}
	}
}