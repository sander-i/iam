// Jenkins 的 GIT_BRANCH 带 origin/ 前缀（如 origin/release/20261107-01），
// 旧条件 startsWith('release/') 永远不成立，导致部署阶段被静默跳过。
def currentBranch() {
  return (env.BRANCH_NAME ?: env.GIT_BRANCH ?: '').replaceFirst('^origin/', '')
}

pipeline {
  agent { label 'rootless' }
  options {
    timestamps()
    buildDiscarder(logRotator(numToKeepStr: '30', artifactNumToKeepStr: '10'))
    timeout(time: 60, unit: 'MINUTES')
    disableConcurrentBuilds()
  }
  environment {
    APP         = 'iam'
    REGISTRY    = "${env.CI_REGISTRY ?: ''}"
    IMAGE       = "${REGISTRY}/open-source/iam"
    TAG         = "${env.GIT_COMMIT.take(8)}"
    CI_BASE     = "${env.CI_CI_BASE ?: ''}"
    INTERNAL_REPO = "${env.CI_INTERNAL_REPO ?: ''}"
    // 构建期 --add-host 的主机别名由 Jenkins 全局环境变量提供，不写死内网域名
    MAVEN_HOST  = "${env.CI_MAVEN_HOST ?: ''}"
    ARTIFACT_HOST = "${env.CI_ARTIFACT_HOST ?: ''}"
    INTERNAL_CA = "${env.CI_INTERNAL_CA ?: ''}"
    DOCKER_HOST = "${env.CI_DOCKER_HOST ?: ''}"
  }
  stages {
    // 内网地址与 CI 目录不入库，由 Jenkins 全局环境变量提供
    stage('Preflight') {
      steps {
        script {
          def missing = []
          if (!env.REGISTRY) { missing << 'CI_REGISTRY' }
          if (!env.CI_BASE) { missing << 'CI_CI_BASE' }
          if (!env.INTERNAL_REPO) { missing << 'CI_INTERNAL_REPO' }
          if (!env.MAVEN_HOST) { missing << 'CI_MAVEN_HOST' }
          if (!env.ARTIFACT_HOST) { missing << 'CI_ARTIFACT_HOST' }
          if (!env.DOCKER_HOST) { missing << 'CI_DOCKER_HOST' }
          if (!env.INTERNAL_CA) { missing << 'CI_INTERNAL_CA' }
          if (missing) {
            error "缺少 Jenkins 环境变量: ${missing.join(', ')}（本仓库不保存内网配置）"
          }
        }
      }
    }
    stage('Test') {
      steps {
        script {
          // 测试使用的环境文件与构建目标一致：master -> stable，release -> pre（首个部署目标）
          def targetEnv = currentBranch() == 'master' ? 'stable' : 'pre'
          // 测试要连宿主发布的 mariadb/redis；BuildKit 默认 driver 不支持自定义网络，
          // 用 host 网络 + *.test.env 里的 127.0.0.1 端口覆盖。
          sh "docker build --provenance=false --network host --secret id=maven_settings,src=${CI_BASE}/maven/settings.xml --secret id=envfile,src=${CI_BASE}/env/${targetEnv}/iam.test.env --secret id=internal_ca,src=${INTERNAL_CA} --add-host ${MAVEN_HOST}:${INTERNAL_REPO} --add-host ${ARTIFACT_HOST}:${INTERNAL_REPO} --target test -t \"\$IMAGE:test-\$TAG\" ."
        }
      }
    }
    stage('Image') {
      steps {
        sh "docker build --provenance=false --secret id=maven_settings,src=${CI_BASE}/maven/settings.xml --secret id=internal_ca,src=${INTERNAL_CA} --add-host ${MAVEN_HOST}:${INTERNAL_REPO} --add-host ${ARTIFACT_HOST}:${INTERNAL_REPO} -t \"\$IMAGE:\$TAG\" ."
      }
    }
    stage('Push') {
      steps {
        retry(3) {
          script {
            // 127.0.0.1/localhost 的仓库只对宿主机 dockerd 可见，Jenkins 容器里的
            // CLI 连不上，docker login 必然失败；本地仓库未启用鉴权，直接推送。
            if (env.REGISTRY.startsWith('127.') || env.REGISTRY.startsWith('localhost')) {
              sh 'docker push "$IMAGE:$TAG"'
            } else {
              withCredentials([usernamePassword(credentialsId: 'gitlab-registry',
                               usernameVariable: 'REG_USER', passwordVariable: 'REG_PASS')]) {
                sh '''
                  echo "$REG_PASS" | docker login "$REGISTRY" -u "$REG_USER" --password-stdin
                  docker push "$IMAGE:$TAG"
                '''
              }
            }
          }
        }
      }
    }
    stage('Deploy pre') {
      when { expression { currentBranch().startsWith('release/') } }
      steps {
        sh '/usr/local/bin/ci-deploy pre "$APP" "$IMAGE:$TAG"'
      }
    }
    stage('Approve pro') {
      when { expression { currentBranch().startsWith('release/') } }
      steps {
        input message: "发布 ${APP}:${TAG} 到 pro？", ok: '发布'
      }
    }
    stage('Deploy pro') {
      when { expression { currentBranch().startsWith('release/') } }
      steps {
        sh '/usr/local/bin/ci-deploy pro "$APP" "$IMAGE:$TAG"'
      }
    }
    stage('Deploy stable') {
      when { expression { currentBranch() == 'master' } }
      steps {
        sh '/usr/local/bin/ci-deploy stable "$APP" "$IMAGE:$TAG"'
      }
    }
  }
  post {
    unsuccessful {
      echo "构建失败: ${env.JOB_NAME} #${env.BUILD_NUMBER}"
    }
  }
}
