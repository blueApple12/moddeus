// Gens rescue: lists (dry run) or drops (-Dsp.evclean.apply=true, or edit APPLY) Fabric event listeners of STALE original mod classes
// (lambdas of Superpowers* classes without __g: left by a failed startup load, they keep running old code).
// Run: node tools/mc.mjs game run --file tools/tests/gens-stale-listeners.java
// drops event listeners of stale ORIGINAL Superpowers classes (not Gens proxies). APPLY=false = dry run
boolean APPLY = Boolean.getBoolean("sp.evclean.apply");
try {
  var setF = Class.forName("net.fabricmc.fabric.impl.base.event.EventFactoryImpl").getDeclaredField("ARRAY_BACKED_EVENTS"); setF.setAccessible(true);
  Class<?> abe = Class.forName("net.fabricmc.fabric.impl.base.event.ArrayBackedEvent");
  Class<?> epd = Class.forName("net.fabricmc.fabric.impl.base.event.EventPhaseData");
  var lockF = abe.getDeclaredField("lock"); lockF.setAccessible(true);
  var phasesF = abe.getDeclaredField("phases"); phasesF.setAccessible(true);
  var rebuild = abe.getDeclaredMethod("rebuildInvoker", int.class); rebuild.setAccessible(true);
  var listF = epd.getDeclaredField("listeners"); listF.setAccessible(true);
  int removed = 0, events = 0;
  java.util.Map<String, Integer> byClass = new java.util.TreeMap<>();
  for (Object ev : new java.util.ArrayList<>((java.util.Set<?>) setF.get(null))) {
    synchronized (lockF.get(ev)) {
      int total = 0, gone = 0;
      for (Object ph : ((java.util.Map<?, ?>) phasesF.get(ev)).values()) {
        Object[] ls = (Object[]) listF.get(ph);
        java.util.List<Object> keep = new java.util.ArrayList<>();
        for (Object o : ls) {
          String n = o.getClass().getName();
          boolean stale = n.startsWith("dev.moddeus.") && n.contains("$$Lambda") && n.substring(n.lastIndexOf('.', n.indexOf("$$Lambda")) + 1).startsWith("Superpowers") && !n.contains("__g");
          if (stale) { gone++; byClass.merge(n.substring(0, n.indexOf("$$Lambda")), 1, Integer::sum); } else keep.add(o);
        }
        if (APPLY && keep.size() != ls.length) {
          Object[] arr = (Object[]) java.lang.reflect.Array.newInstance(ls.getClass().getComponentType(), keep.size());
          for (int i = 0; i < arr.length; i++) arr[i] = keep.get(i);
          listF.set(ph, arr);
        }
        total += APPLY ? keep.size() : ls.length;
      }
      if (gone > 0) { events++; removed += gone; if (APPLY) rebuild.invoke(ev, total); }
    }
  }
  print((APPLY ? "REMOVED " : "would remove ") + removed + " stale listeners in " + events + " events");
  byClass.forEach((k, v) -> print("  " + k + " x" + v));
} catch (Throwable t) { print("ERR " + t); }
