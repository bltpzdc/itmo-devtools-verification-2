package simple;

import java.util.ArrayList;
import java.util.List;

public class RFC {
    private final LCOM lcom = new LCOM();
    private final List<String> strings = new ArrayList<>();

    public void foo() {
        if ( lcom != null ) {
            System.err.println("aboba");
        }
        strings.add("aboba");
        
        System.exit(1);
    }

    public LCOM bar() {
        return lcom;
    }

    public List<LCOM> getOthers() {
        return lcom.getOthers();
    }
}
