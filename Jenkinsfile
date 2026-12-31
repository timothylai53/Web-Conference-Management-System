pipeline {
    agent any

    parameters {
            string(
                name: 'RELEASE_VERSION',
                defaultValue: 'v1.0.0',
                description: 'Semantic version for Docker images (e.g. v1.0.0, v1.1.0)'
            )
        }

    environment {
        DOCKER_HUB_USER = 'sinrou0410'
        // The images docker compose builds: must match "image:" in docker-compose.yml
        // (PipelineConfigTest checks this)
        BACKEND_IMAGE = 'sinrou0410/confease-backend:v1.0'
        FRONTEND_IMAGE = 'sinrou0410/confease-frontend:v1.0'

        RELEASE_VERSION = "${params.RELEASE_VERSION}"
    }

    stages {
        stage('Cleanup') {
            steps {
                // docker-compose.yml needs MYSQL_ROOT_PASSWORD from .env. The CI stack is wiped
                // every build, so random values are fine and no Jenkins credential is needed.
                sh '''
                  if [ ! -f .env ]; then
                    echo "MYSQL_ROOT_PASSWORD=$(head -c 16 /dev/urandom | od -An -tx1 | tr -dc 0-9a-f)" > .env
                    echo "APP_AUTH_SECRET=$(head -c 32 /dev/urandom | od -An -tx1 | tr -dc 0-9a-f)" >> .env
                  fi
                '''
                echo 'Cleaning up old images and containers...'
                // 强制停止旧容器并移除，防止端口占用或旧镜像残留
                sh 'docker compose down --volumes --remove-orphans || true'
            }
        }

        stage('Build Backend') {
            steps {
                echo 'Building Spring Boot Backend (JAR) and running its unit tests...'
                dir('backend') {
                    sh 'chmod +x mvnw'
                    // Unit tests (MockMvc, plus one full-context test on in-memory H2; no MySQL needed) run here; a failure stops the pipeline.
                    // The Playwright E2E tests are excluded and run in the Test stage with -Pe2e.
                    sh './mvnw clean package'
                }
            }
        }

        stage('Frontend Tests & Build') {
            steps {
                echo 'Running ESLint, Angular unit tests and a production build...'
                // The "test" stage of frontend/Dockerfile builds the app, then runs ng lint and ng test,
                // so the agent needs no Node install
                sh 'docker build --target test -t confease-frontend-test ./frontend'
            }
        }

        stage('Deploy') {
            steps {
                echo 'Deploying containers with fresh build...'
                script {
                    // 使用 --build 和 --force-recreate 解决你看到的“一小时前旧镜像”问题
                    sh 'docker compose up -d --build --force-recreate'

                    echo 'Waiting 60s for Database and Services to be fully ready...'
                    sh 'sleep 60'
                }
            }
        }

        stage('Test') {
            steps {
                echo 'Running Playwright E2E Tests...'
                dir('backend') {
                    // E2E tests against the deployed stack; a failure stops the pipeline before the push
                    sh './mvnw test -Pe2e'
                }
            }
        }

        stage('Push to Docker Hub') {
            steps {
            echo "Tagging and Pushing Backend & Frontend (${env.RELEASE_VERSION})"
            script {
                    // Backend
                    sh """
                      docker tag ${BACKEND_IMAGE} ${DOCKER_HUB_USER}/confease-backend:${RELEASE_VERSION}
                      docker tag ${BACKEND_IMAGE} ${DOCKER_HUB_USER}/confease-backend:latest
                      docker push ${DOCKER_HUB_USER}/confease-backend:${RELEASE_VERSION}
                      docker push ${DOCKER_HUB_USER}/confease-backend:latest
                    """

                    // Frontend
                    sh """
                      docker tag ${FRONTEND_IMAGE} ${DOCKER_HUB_USER}/confease-frontend:${RELEASE_VERSION}
                      docker tag ${FRONTEND_IMAGE} ${DOCKER_HUB_USER}/confease-frontend:latest
                      docker push ${DOCKER_HUB_USER}/confease-frontend:${RELEASE_VERSION}
                      docker push ${DOCKER_HUB_USER}/confease-frontend:latest
                    """
                }
            }
        }
    }

    post {
        always {
            // 确保生成 Allure 报告，即使测试失败也能看到截图
            echo 'Generating Allure Report...'
            allure includeProperties: false, results: [[path: 'backend/target/allure-results']]

            // 停止容器以节省服务器资源
            sh 'docker compose down || true'
        }
        success {
            echo '✅ MISSION ACCOMPLISHED: All tests passed and images are on Docker Hub!'
        }
        failure {
            echo '❌ PIPELINE FAILED: Check the Allure report and screenshots.'
        }
    }
}