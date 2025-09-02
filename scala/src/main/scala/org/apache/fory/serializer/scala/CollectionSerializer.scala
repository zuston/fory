/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.apache.fory.serializer.scala

import org.apache.fory.Fory
import org.apache.fory.memory.MemoryBuffer
import org.apache.fory.serializer.collection.CollectionLikeSerializer

import java.util
import scala.collection.{Iterable, mutable}

import scala.util.Try

object ScalaVersionCompat {
  type BuilderFactory[A, T] = Any 
  
  def addToBuilder[A, T](builder: mutable.Builder[A, T], elem: A): mutable.Builder[A, T] = {
    Try(builder.asInstanceOf[{def addOne(elem: A): mutable.Builder[A, T]}].addOne(elem))
      .getOrElse(builder += elem)
  }
  
  def getIterableFactory[A, T <: Iterable[A]](value: T): BuilderFactory[A, T] = {
    Try {
      // Scala 2.13+ 
      value.asInstanceOf[{def iterableFactory: Any}].iterableFactory
    }.getOrElse {
      // Scala 2.12
      value.companion
    }
  }
  
  def getSortedIterableFactory[A, T <: Iterable[A]](value: T): BuilderFactory[A, T] = {
    Try {
      // Scala 2.13+
      value.asInstanceOf[{def sortedIterableFactory: Any}].sortedIterableFactory
    }.getOrElse {
      // Scala 2.12
      value.companion
    }
  }
  
  def createBuilder[A, T](factory: BuilderFactory[A, T]): mutable.Builder[A, T] = {
    Try {
      // Scala 2.13+ Factory
      factory.asInstanceOf[{def newBuilder: mutable.Builder[A, T]}].newBuilder
    }.getOrElse {
      // Scala 2.12 CanBuildFrom
      factory.asInstanceOf[{def apply(): mutable.Builder[A, T]}].apply()
    }
  }
}

/**
 * Serializer for scala collection.
 *
 * The main processes for collection serialization:
 * <li>`onCollectionWrite`: write collection size and scala collection factory, then
 * return a [[java.util.Collection]] adapter for fory java collection framework to invoke.</li>
 * <li>Fory java collection framework write all collection elements by fory protocol.</li>
 *
 * The main processes for collection deserialization:
 * <li>`newCollection`: read and set collection size, read collection factory,
 * create a new [[java.util.Collection]] adapter with the collection builder
 * by factory for java collection framework to invoke.
 * </li>
 * <li>Fory java collection framework read all collection elements by fory protocol,
 * invoke [[java.util.Collection#add]] to add it into builder.</li>
 * <li>`onCollectionRead`: create scala collection from builder.</li>
 */
abstract class AbstractScalaCollectionSerializer[A, T <: Iterable[A]](fory: Fory, cls: Class[T])
  extends CollectionLikeSerializer[T](fory, cls) {
  override def onCollectionWrite(buffer: MemoryBuffer, value: T): util.Collection[_]

  override def read(buffer: MemoryBuffer): T = {
    val collection = newCollection(buffer)
    val numElements = getAndClearNumElements()
    if (numElements != 0) readElements(fory, buffer, collection, numElements)
    onCollectionRead(collection)
  }

  override def newCollection(buffer: MemoryBuffer): util.Collection[_] = {
    val numElements = buffer.readVarUint32()
    setNumElements(numElements)
    val factory = fory.readRef(buffer).asInstanceOf[ScalaVersionCompat.BuilderFactory[A, T]]
    val builder = ScalaVersionCompat.createBuilder(factory)
    builder.sizeHint(numElements)
    new JavaCollectionBuilder[A, T](builder)
  }

  override def onCollectionRead(collection: util.Collection[_]): T = {
    collection.asInstanceOf[JavaCollectionBuilder[A, T]].builder.result()
  }
}

/**
 * A Iterable adapter to wrap scala iterable into a [[java.lang.Iterable]].
 *
 *
 */
private trait JavaIterable[A] extends java.lang.Iterable[A] {
  override def iterator(): util.Iterator[A] = new util.Iterator[A] {
    private val iterator = createIterator()

    override def hasNext: Boolean = iterator.hasNext

    override def next(): A = iterator.next
  }

  protected def createIterator(): Iterator[A]
}

/**
 * A Collection adapter which wrap scala iterable into a [[java.util.Collection]].
 *
 *
 */
private class CollectionAdapter[A, T](coll: scala.collection.Iterable[A])
  extends util.AbstractCollection[A] with JavaIterable[A] {
  private var length: Int = -1

  override def size: Int = {
    if (length < 0) {
      length = coll.size
    }
    length
  }

  override protected def createIterator(): Iterator[A] = coll.iterator

  override def spliterator(): util.Spliterator[A] = super.spliterator()
}

/**
 * A List adapter which wrap scala Seq into a [[java.util.List]].
 *
 *
 */
private class ListAdapter[A](coll: scala.collection.Seq[A])
  extends util.AbstractList[A] with JavaIterable[A] {
  override def get(index: Int): A = coll(index)

  override protected def createIterator(): Iterator[A] = coll.iterator

  override def spliterator(): util.Spliterator[A] = super.spliterator()

  override def size(): Int = coll.size
}

/**
 * A Collection adapter which build scala collection from elements.
 *
 *
 */
private class JavaCollectionBuilder[A, T](val builder: mutable.Builder[A, T])
  extends util.AbstractCollection[A] {
  override def add(e: A): Boolean = {
    ScalaVersionCompat.addToBuilder(builder, e)
    true
  }

  override def iterator(): util.Iterator[A] = ???

  override def size(): Int = ???
}

/**
 * Serializer for scala iterables.
 *
 *
 */
class ScalaCollectionSerializer[A, T <: Iterable[A]] (fory: Fory, cls: Class[T])
  extends AbstractScalaCollectionSerializer[A, T](fory, cls) {
  override def onCollectionWrite(buffer: MemoryBuffer, value: T): util.Collection[_] = {
    val factory = ScalaVersionCompat.getIterableFactory[A, T](value)
    val adapter = new CollectionAdapter[A, T](value)
    buffer.writeVarUint32Small7(adapter.size)
    fory.writeRef(buffer, factory)
    adapter
  }
}

/**
 * Serializer for scala sorted set.
 *
 *
 */
class ScalaSortedSetSerializer[A, T <: scala.collection.SortedSet[A]](fory: Fory, cls: Class[T])
  extends AbstractScalaCollectionSerializer[A, T](fory, cls) {
  override def onCollectionWrite(buffer: MemoryBuffer, value: T): util.Collection[_] = {
    buffer.writeVarUint32Small7(value.size)
    val factory = Try {
      // Scala 2.13+ 方式
      value.asInstanceOf[{def sortedIterableFactory: Any}].sortedIterableFactory
        .asInstanceOf[{def evidenceIterableFactory[B](ord: Ordering[B]): Any}]
        .evidenceIterableFactory[Any](value.ordering.asInstanceOf[Ordering[Any]])
    }.getOrElse {
      // Scala 2.12 方式
      value.companion.asInstanceOf[{def newCanBuildFrom[B](ord: Ordering[B]): Any}]
        .newCanBuildFrom(value.ordering)
    }
    fory.writeRef(buffer, factory)
    new CollectionAdapter[A, T](value)
  }
}

/**
 * Serializer for scala [[Seq]].
 *
 *
 */
class ScalaSeqSerializer[A, T <: Seq[A]](fory: Fory, cls: Class[T])
  extends AbstractScalaCollectionSerializer[A, T](fory, cls) {
  override def onCollectionWrite(buffer: MemoryBuffer, value: T): util.Collection[_] = {
    val factory = ScalaVersionCompat.getIterableFactory[A, T](value)
    val adapter = new ListAdapter[A](value)
    buffer.writeVarUint32Small7(adapter.size)
    fory.writeRef(buffer, factory)
    adapter
  }
}
