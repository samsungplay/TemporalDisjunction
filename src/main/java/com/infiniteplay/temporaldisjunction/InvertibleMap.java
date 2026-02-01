package com.infiniteplay.temporaldisjunction;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ListMultimap;
import com.google.common.collect.Multimaps;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

import java.util.*;

public class InvertibleMap<K,V> {

    Object2ObjectMap<K,V> map = Object2ObjectMaps.synchronize(new Object2ObjectOpenHashMap<>());

    ListMultimap<V,K> multimap = ArrayListMultimap.create();

    public InvertibleMap() {
        multimap = Multimaps.synchronizedListMultimap(multimap);
    }

    public V get(K key) {
      return map.get(key);
    }

    public void clear() {
        map.clear();
        multimap.clear();
    }

    public void put(K key, V value)
    {
        map.put(key,value);
        multimap.put(value,key);
    }

    public void putIfAbsent(K key, V value) {
        if(map.get(key) == null)
        {
            map.put(key,value);
            multimap.put(value,key);
        }
    }

    public Collection<K> getKeys(V value) {
        return multimap.get(value);
    }

    public void removeByValue(V value) {

        List<K> keys = multimap.removeAll(value);

        for(K key : keys) {
            map.remove(key)
;        }


    }

    public V remove(K key) {
       V value = map.remove(key);

        Set<V> valuesBuffer = new HashSet<>();

        multimap.entries().forEach(vkEntry -> {
            if(vkEntry.getValue() == key) {
                valuesBuffer.add(vkEntry.getKey());
            }
        });

        for(V value1 : valuesBuffer) {
            multimap.removeAll(value1);
        }


        return value;
    }

    public int size() {
        return multimap.size();
    }

    public int sizeRaw() {
        return map.size();
    }


}
