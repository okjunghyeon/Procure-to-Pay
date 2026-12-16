package com.procuretopay.domain.member.exception;

import com.procuretopay.common.exception.CustomException;

public class MemberException extends CustomException {

    public MemberException(MemberExceptionCode errorCode) {
        super(errorCode);
    }
}
