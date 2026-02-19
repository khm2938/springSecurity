package com.zeus.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

import com.zeus.common.security.CustomAccessDeniedHandler;
import com.zeus.common.security.CustomLoginSuccessHandler;

import jakarta.servlet.DispatcherType;
import lombok.extern.slf4j.Slf4j;

@Configuration
@EnableWebSecurity
@Slf4j
public class SecurityConfig {

	/**
	 * ✅ 1) "어떤 요청을 허용/차단할지"
	 * ✅ 2) "로그인/로그아웃을 어떤 URL로 할지"
	 * ✅ 3) "예외(권한없음) 처리"
	 *
	 * 위 3가지를 SecurityFilterChain에서 설정합니다.
	 */
	@Bean
	SecurityFilterChain filterChain(HttpSecurity httpSecurity) throws Exception {
		log.info("---- SecurityConfig enabled");

		// (학습용) CSRF 비활성화
		httpSecurity.csrf(csrf -> csrf.disable());

		// 1) 인가 정책(Authorization)
		httpSecurity.authorizeHttpRequests(auth -> auth
				// 서버 내부에서 JSP 찾으러 가는 FORWARD는 검사하지 말고 통과
				.dispatcherTypeMatchers(DispatcherType.FORWARD).permitAll()

				// 모두 허용
				.requestMatchers("/", "/accessError", "/login", "/loginPro", "/error").permitAll()
				.requestMatchers("/board/list").permitAll()
				.requestMatchers("/notice/list").permitAll()

				// 권한이 있어야 허용
				.requestMatchers("/board/register").hasRole("MEMBER")
				.requestMatchers("/notice/register").hasRole("ADMIN")

				// 그 외 모든 요청은 로그인 필요
				.anyRequest().authenticated()
		);

		// 2) 권한 부족(403) 예외 처리
		httpSecurity.exceptionHandling(exception -> exception.accessDeniedHandler(createAccessDeniedHandler()));

		// 3) 로그인 설정
		httpSecurity.formLogin(form -> form
				.loginPage("/login")             // GET: 커스텀 로그인 페이지
				.loginProcessingUrl("/loginPro") // POST: 실제 로그인 처리
				.successHandler(createAuthenticationSuccessHandler())
				.permitAll()
		);

		// 4) 로그아웃 설정
		httpSecurity.logout(logout -> logout
				.logoutUrl("/logout")
				.logoutSuccessUrl("/login?logout")
				.invalidateHttpSession(true)
				.deleteCookies("JSESSIONID", "remember-me")
				.permitAll()
		);

		return httpSecurity.build();
	}

	/**
	 * ✅ Spring Boot 4 + Spring Security 7에 맞춘 "인증(로그인) 사용자 저장소" 설정
	 * - 예전처럼 AuthenticationManagerBuilder를 주입받아 설정하는 방식 대신
	 * - UserDetailsService 빈을 만들어서 사용합니다.
	 */
	@Bean
	public UserDetailsService userDetailsService(PasswordEncoder passwordEncoder) {
		UserDetails member = User.builder()
				.username("member")
				.password(passwordEncoder.encode("1234"))
				.roles("MEMBER")
				.build();

		UserDetails admin = User.builder()
				.username("admin")
				.password(passwordEncoder.encode("1234"))
				.roles("ADMIN", "MEMBER")
				.build();

		return new InMemoryUserDetailsManager(member, admin);
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		// 기본: bcrypt(추천) + {id} prefix 처리를 알아서 해주는 델리게이팅 인코더
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	public AccessDeniedHandler createAccessDeniedHandler() {
		return new CustomAccessDeniedHandler();
	}

	@Bean
	public AuthenticationSuccessHandler createAuthenticationSuccessHandler() {
		return new CustomLoginSuccessHandler();
	}

	@Bean
	public WebSecurityCustomizer webSecurityCustomizer() {
		// 정적 자원은 시큐리티 필터 자체를 타지 않게 설정
		return (web) -> web.ignoring().requestMatchers("/css/**", "/js/**", "/img/**", "/favicon.ico");
	}
}
