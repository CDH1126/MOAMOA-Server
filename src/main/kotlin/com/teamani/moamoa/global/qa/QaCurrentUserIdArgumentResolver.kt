package com.teamani.moamoa.global.qa

import com.teamani.moamoa.global.auth.CurrentUserId
import com.teamani.moamoa.global.exception.ApiException
import com.teamani.moamoa.global.exception.ErrorCode
import com.teamani.moamoa.user.repository.AppUserRepository
import org.springframework.core.MethodParameter
import org.springframework.web.bind.support.WebDataBinderFactory
import org.springframework.web.context.request.NativeWebRequest
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.method.support.ModelAndViewContainer

// QA 모드에서 액세스 토큰 대신 X-QA-User 헤더의 QA 사용자 번호로 @CurrentUserId 주입
// Authorization 헤더는 확인하지 않고, X-QA-User 헤더가 없으면 QA 사용자 1
class QaCurrentUserIdArgumentResolver(
    private val appUserRepository: AppUserRepository
) : HandlerMethodArgumentResolver {

    override fun supportsParameter(parameter: MethodParameter): Boolean =
        parameter.hasParameterAnnotation(CurrentUserId::class.java)

    override fun resolveArgument(
        parameter: MethodParameter,
        mavContainer: ModelAndViewContainer?,
        webRequest: NativeWebRequest,
        binderFactory: WebDataBinderFactory?
    ): Long {
        val number = parseNumber(webRequest.getHeader(QaUsers.HEADER))

        // 서버 실행 중 DB 정리·탈퇴로 QA 사용자가 없어진 경우는 재시작 시 초기화기가 다시 생성
        val user = appUserRepository.findByEmail(QaUsers.email(number))
            ?: throw ApiException(ErrorCode.INTERNAL_ERROR, "QA 사용자 ${number}이 없습니다. 서버를 다시 시작해 주세요.")
        return checkNotNull(user.id) { "사용자 식별자가 없습니다." }
    }

    private fun parseNumber(header: String?): Int {
        if (header == null) {
            return QaUsers.DEFAULT_NUMBER
        }
        return header.trim().toIntOrNull()?.takeIf { it in QaUsers.NUMBERS }
            ?: throw ApiException(ErrorCode.INPUT_ERROR, INVALID_HEADER_MESSAGE)
    }

    companion object {
        private val INVALID_HEADER_MESSAGE = "${QaUsers.HEADER} 헤더는 1~${QaUsers.COUNT} 사이의 숫자여야 합니다."
    }
}
