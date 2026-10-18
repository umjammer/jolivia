package org.dyndns.jkiddo.dmp;

import java.io.Serial;


public class ProtocolViolationException extends Exception {

    /**
     *
     */
    @Serial
    private static final long serialVersionUID = 8644472754144298352L;

    public ProtocolViolationException(String msg, Throwable t) {
        super(msg, t);
    }
}
