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

package org.apache.fory.serializer.scala;

import org.apache.fory.AbstractThreadSafeFory;
import org.apache.fory.Fory;
import org.apache.fory.ThreadSafeFory;
import org.apache.fory.resolver.ClassResolver;
import org.apache.fory.serializer.Serializer;
import org.apache.fory.serializer.SerializerFactory;
import scala.collection.immutable.NumericRange;
import scala.collection.immutable.Range;

import static org.apache.fory.serializer.scala.ToFactorySerializers.IterableToFactoryClass;
import static org.apache.fory.serializer.scala.ToFactorySerializers.MapToFactoryClass;

public class ScalaSerializers {

  public static void registerSerializers(ThreadSafeFory fory) {
    registerSerializers((AbstractThreadSafeFory) fory);
  }

  public static void registerSerializers(Fory fory) {
    ClassResolver resolver = setSerializerFactory(fory);

    // Seq
    resolver.register(scala.collection.immutable.List.class);
    resolver.register(scala.collection.immutable.List$.class);
    resolver.register("scala.collection.immutable.$colon$colon");
    resolver.register(scala.collection.immutable.Nil$.class);
    resolver.register(scala.collection.immutable.Vector.class);
    resolver.register(scala.collection.immutable.Vector$.class);
    resolver.register("scala.collection.immutable.Vector0$");
    resolver.register("scala.collection.immutable.Vector1");
    resolver.register("scala.collection.immutable.Vector2");
    resolver.register("scala.collection.immutable.Vector3");
    resolver.register("scala.collection.immutable.Vector4");
    resolver.register("scala.collection.immutable.Vector5");
    resolver.register("scala.collection.immutable.Vector6");
    resolver.register(scala.collection.immutable.Queue.class);
    resolver.register(scala.collection.immutable.Queue$.class);

    try {
      Class<?> lazyListClass = Class.forName("scala.collection.immutable.LazyList");
      resolver.register(lazyListClass);
      Class<?> lazyListCompanionClass = Class.forName("scala.collection.immutable.LazyList$");
      resolver.register(lazyListCompanionClass);
    } catch (ClassNotFoundException e) {
      // Scala 2.12
      try {
        resolver.register(scala.collection.immutable.Stream.class);
        resolver.register(scala.collection.immutable.Stream$.class);
      } catch (Exception ex) {
      }
    }

    try {
      Class<?> arraySeqClass = Class.forName("scala.collection.immutable.ArraySeq");
      resolver.register(arraySeqClass);
      Class<?> arraySeqCompanionClass = Class.forName("scala.collection.immutable.ArraySeq$");
      resolver.register(arraySeqCompanionClass);
    } catch (ClassNotFoundException e) {
    }

    // Set
    resolver.register(scala.collection.immutable.Set.class);
    resolver.register(scala.collection.immutable.Set$.class);
    resolver.register(scala.collection.immutable.Set.Set1.class);
    resolver.register(scala.collection.immutable.Set.Set2.class);
    resolver.register(scala.collection.immutable.Set.Set3.class);
    resolver.register(scala.collection.immutable.Set.Set4.class);
    resolver.register(scala.collection.immutable.HashSet.class);
    resolver.register(scala.collection.immutable.TreeSet.class);
    resolver.register(scala.collection.immutable.TreeSet$.class);
    resolver.register(scala.collection.immutable.HashSet$.class);
    resolver.register(scala.collection.immutable.ListSet.class);
    resolver.register(scala.collection.immutable.ListSet$.class);
    resolver.register("scala.collection.immutable.Set$EmptySet$");
    resolver.register("scala.collection.immutable.SetBuilderImpl");
    resolver.register("scala.collection.immutable.SortedMapOps$ImmutableKeySortedSet");

    // Map
    resolver.register(scala.collection.immutable.Map.class);
    resolver.register(scala.collection.immutable.Map$.class);
    resolver.register(scala.collection.immutable.Map.Map1.class);
    resolver.register(scala.collection.immutable.Map.Map2.class);
    resolver.register(scala.collection.immutable.Map.Map3.class);
    resolver.register(scala.collection.immutable.Map.Map4.class);
    resolver.register(scala.collection.immutable.Map.WithDefault.class);
    resolver.register("scala.collection.immutable.MapBuilderImpl");
    resolver.register("scala.collection.immutable.Map$EmptyMap$");
    resolver.register("scala.collection.immutable.SeqMap$EmptySeqMap$");
    resolver.register(scala.collection.immutable.HashMap.class);
    resolver.register(scala.collection.immutable.HashMap$.class);
    resolver.register(scala.collection.immutable.TreeMap.class);
    resolver.register(scala.collection.immutable.TreeMap$.class);
    resolver.register(scala.collection.immutable.SortedMap$.class);

    // Scala 2.13+
    try {
      Class<?> treeSeqMapClass = Class.forName("scala.collection.immutable.TreeSeqMap");
      resolver.register(treeSeqMapClass);
      Class<?> treeSeqMapCompanionClass = Class.forName("scala.collection.immutable.TreeSeqMap$");
      resolver.register(treeSeqMapCompanionClass);
    } catch (ClassNotFoundException e) {
      // Scala 2.12
    }

    resolver.register(scala.collection.immutable.ListMap.class);
    resolver.register(scala.collection.immutable.ListMap$.class);
    resolver.register(scala.collection.immutable.IntMap.class);
    resolver.register(scala.collection.immutable.IntMap$.class);
    resolver.register(scala.collection.immutable.LongMap.class);
    resolver.register(scala.collection.immutable.LongMap$.class);

    // Range
    resolver.register("scala.math.Numeric$IntIsIntegral$");
    resolver.register("scala.math.Numeric$LongIsIntegral$");
    resolver.registerSerializer(Range.Inclusive.class, new RangeSerializer(fory, Range.Inclusive.class));

    try {
      Class<?> exclusiveClass = Class.forName("scala.collection.immutable.Range$Exclusive");
      resolver.registerSerializer(exclusiveClass, new RangeSerializer(fory, exclusiveClass));
    } catch (ClassNotFoundException e) {
    }

    resolver.registerSerializer(NumericRange.class, new NumericRangeSerializer(fory, NumericRange.class));

    try {
    Class<?> numericExclusiveClass = Class.forName("scala.collection.immutable.NumericRange$Exclusive");
    resolver.registerSerializer(numericExclusiveClass,
    new NumericRangeSerializer(fory, numericExclusiveClass));
    } catch (ClassNotFoundException e) {
    }

    try {
    Class<?> numericInclusiveClass = Class.forName("scala.collection.immutable.NumericRange$Inclusive");
    resolver.registerSerializer(numericInclusiveClass,
    new NumericRangeSerializer(fory, numericInclusiveClass));
    } catch (ClassNotFoundException e) {
    }

    try {
      Class<?> serializeEndClass = Class.forName("scala.collection.generic.SerializeEnd$");
      resolver.register(serializeEndClass);
    } catch (ClassNotFoundException e) {
    }

    try {
      Class<?> defaultSerializationProxyClass = Class.forName("scala.collection.generic.DefaultSerializationProxy");
      resolver.register(defaultSerializationProxyClass);
    } catch (ClassNotFoundException e) {
    }

    try {
      Class<?> moduleSerializationProxyClass = Class.forName("scala.runtime.ModuleSerializationProxy");
      resolver.register(moduleSerializationProxyClass);
    } catch (ClassNotFoundException e) {
    }

    // mutable collection types
    resolver.register(scala.collection.mutable.StringBuilder.class);
    resolver.register(scala.collection.mutable.ArrayBuffer.class);
    resolver.register(scala.collection.mutable.ArrayBuffer$.class);

    try {
      Class<?> mutableArraySeqClass = Class.forName("scala.collection.mutable.ArraySeq");
      resolver.register(mutableArraySeqClass);
      Class<?> mutableArraySeqCompanionClass = Class.forName("scala.collection.mutable.ArraySeq$");
      resolver.register(mutableArraySeqCompanionClass);
    } catch (ClassNotFoundException e) {
    }

    resolver.register(scala.collection.mutable.ListBuffer.class);
    resolver.register(scala.collection.mutable.ListBuffer$.class);
    resolver.register(scala.collection.mutable.Buffer$.class);

    try {
      Class<?> arrayDequeClass = Class.forName("scala.collection.mutable.ArrayDeque");
      resolver.register(arrayDequeClass);
      Class<?> arrayDequeCompanionClass = Class.forName("scala.collection.mutable.ArrayDeque$");
      resolver.register(arrayDequeCompanionClass);
    } catch (ClassNotFoundException e) {
    }

    resolver.register(scala.collection.mutable.HashSet.class);
    resolver.register(scala.collection.mutable.HashSet$.class);
    resolver.register(scala.collection.mutable.TreeSet.class);
    resolver.register(scala.collection.mutable.TreeSet$.class);

    resolver.register(scala.collection.mutable.HashMap.class);
    resolver.register(scala.collection.mutable.HashMap$.class);
    resolver.register(scala.collection.mutable.TreeMap.class);
    resolver.register(scala.collection.mutable.TreeMap$.class);
    resolver.register(scala.collection.mutable.LinkedHashMap.class);
    resolver.register(scala.collection.mutable.LinkedHashMap$.class);
    resolver.register(scala.collection.mutable.LinkedHashSet.class);
    resolver.register(scala.collection.mutable.LinkedHashSet$.class);
    resolver.register(scala.collection.mutable.LongMap.class);
    resolver.register(scala.collection.mutable.LongMap$.class);

    resolver.register(scala.collection.mutable.Queue.class);
    resolver.register(scala.collection.mutable.Queue$.class);
    resolver.register(scala.collection.mutable.Stack.class);
    resolver.register(scala.collection.mutable.Stack$.class);
    resolver.register(scala.collection.mutable.BitSet.class);
    resolver.register(scala.collection.mutable.BitSet$.class);
  }

  private static ClassResolver setSerializerFactory(Fory fory) {
    ClassResolver resolver = fory.getClassResolver();
    ScalaDispatcher dispatcher = new ScalaDispatcher();
    SerializerFactory factory = resolver.getSerializerFactory();
    if (factory != null) {
      SerializerFactory newFactory = (f, cls) -> {
        Serializer serializer = factory.createSerializer(f, cls);
        if (serializer == null) {
          serializer = dispatcher.createSerializer(f, cls);
        }
        return serializer;
      };
      resolver.setSerializerFactory(newFactory);
    } else {
      resolver.setSerializerFactory(dispatcher);
    }
    return resolver;
  }
}
