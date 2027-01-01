@echo off
REM ========================================
REM AM 项目测试执行脚本
REM ========================================

echo.
echo ========================================
echo   AM 项目单元测试执行工具
echo ========================================
echo.

REM 检查 Maven 是否安装
where mvn >nul 2>nul
if %ERRORLEVEL% NEQ 0 (
    echo [错误] 未检测到 Maven，请先安装 Maven 并配置环境变量
    pause
    exit /b 1
)

echo [信息] Maven 版本:
mvn -version
echo.

REM 选择测试类型
echo 请选择测试类型:
echo [1] 运行所有单元测试（快速，使用 Mock）
echo [2] 运行权限服务测试
echo [3] 运行菜单服务测试
echo [4] 运行用户平台服务测试
echo [5] 运行集成测试（需要数据库）
echo [6] 生成测试报告
echo [0] 退出
echo.

set /p choice=请输入选项 (0-6): 

if "%choice%"=="1" goto run_all_unit_tests
if "%choice%"=="2" goto run_permission_tests
if "%choice%"=="3" goto run_menu_tests
if "%choice%"=="4" goto run_user_platform_tests
if "%choice%"=="5" goto run_integration_tests
if "%choice%"=="6" goto generate_report
if "%choice%"=="0" goto end
goto invalid_choice

:run_all_unit_tests
echo.
echo ========================================
echo   运行所有单元测试
echo ========================================
mvn test -Dtest="*Test" -DfailIfNoTests=false
goto test_complete

:run_permission_tests
echo.
echo ========================================
echo   运行权限服务测试
echo ========================================
mvn test -Dtest=PermissionAppServiceImplTest
goto test_complete

:run_menu_tests
echo.
echo ========================================
echo   运行菜单服务测试
echo ========================================
mvn test -Dtest=MenuAppServiceImplTest
goto test_complete

:run_user_platform_tests
echo.
echo ========================================
echo   运行用户平台服务测试
echo ========================================
mvn test -Dtest=UserPlatformAppServiceImplTest
goto test_complete

:run_integration_tests
echo.
echo ========================================
echo   运行集成测试
echo ========================================
echo [警告] 集成测试需要 MySQL 数据库 iam_test
echo.
set /p db_confirm=确认数据库已准备？(y/n): 
if /i "%db_confirm%"=="y" (
    mvn test -Dtest=PlatformPermissionIntegrationTest
) else (
    echo [取消] 集成测试已取消
)
goto test_complete

:generate_report
echo.
echo ========================================
echo   生成测试报告
echo ========================================
mvn surefire-report:report
echo.
echo [完成] 测试报告已生成到 target/site/surefire-report.html
start target\site\surefire-report.html
goto end

:test_complete
echo.
if %ERRORLEVEL% EQU 0 (
    echo [成功] 测试执行完成！
) else (
    echo [失败] 测试执行失败，请检查错误信息
)
goto end

:invalid_choice
echo.
echo [错误] 无效的选项，请重新运行脚本
goto end

:end
echo.
echo ========================================
pause
