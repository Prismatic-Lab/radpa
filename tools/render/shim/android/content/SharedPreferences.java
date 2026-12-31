package android.content;
public class SharedPreferences { final java.util.HashMap<String, Object> m = new java.util.HashMap<>();
 public int getInt(String k, int d) { Object o = m.get(k); return o == null ? d : (Integer) o; } public boolean getBoolean(String k, boolean d) { Object o = m.get(k); return o == null ? d : (Boolean) o; }
 public Editor edit() { return new Editor(); }
 public class Editor { public Editor putInt(String k, int v) { m.put(k, v); return this; } public Editor putBoolean(String k, boolean v) { m.put(k, v); return this; } public void apply() {} public boolean commit(){return true;} } }
