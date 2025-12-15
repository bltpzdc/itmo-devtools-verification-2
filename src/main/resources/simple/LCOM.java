package simple;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class LCOM implements Serializable {
    int a = 0;
    int b = 42;
    List<LCOM> others = new ArrayList<>();

    public void incA() {
        ++a;
    }

    public void incB() {
        ++b;
    }

    public void addLCOM(LCOM lcom) {
        others.add(lcom);
    }

    public List<LCOM> getOthers() {
        return others;
    }

    public void clear() {
        others.clear();
        a = 0;
    }
}
