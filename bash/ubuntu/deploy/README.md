# 部署操作流程

## 授予执行权限
chmod +x install_sso.sh uninstall_sso.sh

## 安装部署（需root）
### 进入部署文件目录
cd deploy/files/

#### 生成JAR文件校验码
sha256sum sso-server.jar > checksum.txt

#### 验证文件内容
cat checksum.txt
#### 应显示类似：a1b2c3...123456  sso-server.jar
### 检查部署包结构
ls deploy/files/ | grep sso-server.jar

### 执行安装（需要root）
sudo ./install_sso.sh

### 验证文件部署
ls -l /opt/sso/sso-server.jar
# 应显示类似：-r-x------ 1 ssoapp ssoapp 123456 Jul 1 10:00 /opt/sso/sso-server.jar

## 卸载测试
sudo ./uninstall_sso.sh


# 关键安全加固措施

## 1. JAR文件保护
sudo chmod 500 /opt/sso/sso-server.jar
sudo chattr +i /opt/sso/sso-server.jar


## 2. 日志轮转配置
cat <<EOF > /etc/logrotate.d/sso
/var/log/sso/*.log {
daily
missingok
rotate 30
compress
delaycompress
notifempty
create 640 ssoapp ssoapp
}
EOF


# 部署验证方法

## 服务状态检查
systemctl status sso

## 端口监听验证
ss -tulnp | grep java

## 日志监控
journalctl -u sso.service -f

## 健康检查接口（示例）
curl -s http://localhost:8080/actuator/health | jq .


# 异常处理方案

## 安装失败排查流程：
1. 检查/var/log/sso/下的错误日志
2. 手动执行启动脚本调试：
   sudo -u ssoapp /opt/sso/sso-server.sh start
3. 验证Java环境：
   sudo -u ssoapp /usr/lib/jvm/java-17-openjdk/bin/java -version
4. 检查SELinux状态：
   getenforce && audit2why -a


# 多节点部署扩展

## 使用Ansible批量部署（示例playbook）
- hosts: sso_cluster
  become: yes
  tasks:
    - name: 部署SSO服务
      ansible.builtin.script: install_sso.sh
    - name: 分发JAR文件
      ansible.builtin.copy:
      src: sso-server.jar
      dest: /opt/sso/
      owner: ssoapp
      group: ssoapp
      mode: '0500'