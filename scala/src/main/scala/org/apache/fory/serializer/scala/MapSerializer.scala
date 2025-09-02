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
import org.apache.fory.collection.MapEntry
import org.apache.fory.memory.MemoryBuffer
import org.apache.fory.serializer.collection.MapLikeSerializer

import java.util
import scala.collection.{mutable}
import scala.util.Try

object MapVersionCompat {
  type MapBuilderFactory[K, V, T] = Any

  def addToMapBuilder[K, V, T](builder: mutable.Builder[(K, V), T], key: K, value: V): mutable.Builder[(K, V), T] = {
    Try(builder.asInstanceOf[{def addOne(elem: (K, V)): mutable.Builder[(K, V), T]}].addOne((key, value)))
      .getOrElse(builder += ((key, value)))
  }

  def getMapFactory[K, V, T <: scala.collection.Map[K, V]](value: T): MapBuilderFactory[K, V, T] = {
    Try {
      // Scala 2.13+
      value.asInstanceOf[{def mapFactory: Any}].mapFactory
        .asInstanceOf[{def mapFactory[A, B]: Any}].mapFactory[Any, Any]
    }.getOrElse {
      // Scala 2.12
      value.companion
    }
  }

  def createMapBuilder[K, V, T](factory: MapBuilderFactory[K, V, T]): mutable.Builder[(K, V), T] = {
    Try {
      factory.asInstanceOf[{def newBuilder: mutable.Builder[(K, V), T]}].newBuilder
    }.getOrElse {
      factory.asInstanceOf[{def apply(): mutable.Builder[(K, V), T]}].apply()
    }
  }
}

/**
 * Serializer for scala map.
 *
 * The main processes for map serialization:
 * <li>`onMapWrite`: write map size and scala map factory, then
 * return a [[java.util.Map]] adapter for fory java map framework to invoke.</li>
 * <li>Fory java map framework write all map elements by fory protocol.</li>
 *
 * The main processes for map deserialization:
 * <li>`newMap`: read and set map size, read map factory,
 * create a new [[java.util.Map]] adapter with the map builder
 * by factory for java map framework to invoke.
 * </li>
 * <li>Fory java map framework read all map elements by fory protocol,
 * invoke [[java.util.Map#put]] to add it into builder.</li>
 * <li>`onMapRead`: create scala map from builder.</li>
 */
abstract class AbstractScalaMapSerializer[K, V, T](fory: Fory, cls: Class[T])
  extends MapLikeSerializer[T](fory, cls) {
  def onMapWrite(buffer: MemoryBuffer, value: T): util.Map[_, _]

  override def read(buffer: MemoryBuffer): T = {
    val map = newMap(buffer)
    val numElements = getAndClearNumElements()
    if (numElements != 0) readElements(buffer, numElements, map)
    onMapRead(map)
  }

  override def newMap(buffer: MemoryBuffer): util.Map[_, _] = {
    val numElements = buffer.readVarUint32()
    setNumElements(numElements)
    val factory = fory.readRef(buffer).asInstanceOf[MapVersionCompat.MapBuilderFactory[K, V, T]]
    val builder = MapVersionCompat.createMapBuilder(factory)
    builder.sizeHint(numElements)
    new MapBuilder[K, V, T](builder)
  }

  override def onMapCopy(map: util.Map[_, _]): T = {
    map.asInstanceOf[MapBuilder[K, V, T]].builder.result()
  }

  override def onMapRead(map: util.Map[_, _]): T = {
    map.asInstanceOf[MapBuilder[K, V, T]].builder.result()
  }
}

/**
 * A [[util.Map]] adapter to wrap scala map as a java [[util.Map]].
 *
 *
 */
private class MapAdapter[K, V](map: scala.collection.Map[K, V])
  extends util.AbstractMap[K, V] {
  override def entrySet(): util.Set[util.Map.Entry[K, V]] = new util.AbstractSet[util.Map.Entry[K, V]] {
    override def size(): Int = map.size

    override def iterator(): util.Iterator[util.Map.Entry[K, V]] = new util.Iterator[util.Map.Entry[K, V]] {
      private val it = map.iterator

      override def hasNext: Boolean = it.hasNext

      override def next(): util.Map.Entry[K, V] = {
        val e = it.next()
        new MapEntry[K, V](e._1, e._2)
      }
    }
  }
}

/**
 * A [[util.Map]] adapter to build scala [[scala.collection.Map]] from elements.
 *
 *
 */
private class MapBuilder[K, V, T](val builder: mutable.Builder[(K, V), T])
  extends util.AbstractMap[K, V] {
  override def entrySet(): util.Set[util.Map.Entry[K, V]] = ???

  override def put(key: K, value: V): V = {
    MapVersionCompat.addToMapBuilder(builder, key, value)
    value
  }
}

/**
 * Serializer for scala map.
 *
 *
 */
class ScalaMapSerializer[K, V, T <: scala.collection.Map[K, V]](fory: Fory, cls: Class[T])
  extends AbstractScalaMapSerializer[K, V, T](fory, cls) {
  override def onMapWrite(buffer: MemoryBuffer, value: T): util.Map[_, _] = {
    val factory = MapVersionCompat.getMapFactory[K, V, T](value)
    buffer.writeVarUint32Small7(value.size)
    fory.writeRef(buffer, factory)
    new MapAdapter[K, V](value)
  }
}

/**
 * Serializer for scala sorted map.
 *
 *
 */
class ScalaSortedMapSerializer[K, V, T <: scala.collection.SortedMap[K, V]](fory: Fory, cls: Class[T])
  extends AbstractScalaMapSerializer[K, V, T](fory, cls) {
  override def onMapWrite(buffer: MemoryBuffer, value: T): util.Map[_, _] = {
    buffer.writeVarUint32Small7(value.size)
    val factory = Try {
      // Scala 2.13+
      value.asInstanceOf[{def sortedMapFactory: Any}].sortedMapFactory
        .asInstanceOf[{def sortedMapFactory[A, B](ord: Ordering[A]): Any}]
        .sortedMapFactory[Any, Any](value.ordering.asInstanceOf[Ordering[Any]])
    }.getOrElse {
      // Scala 2.12
      value.companion.asInstanceOf[{def newCanBuildFrom[A, B](ord: Ordering[A]): Any}]
        .newCanBuildFrom(value.ordering)
    }
    fory.writeRef(buffer, factory)
    new MapAdapter[K, V](value)
  }
}
