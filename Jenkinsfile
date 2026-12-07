pipeline {
  agent any

  options {
    timestamps()
    disableConcurrentBuilds()
    buildDiscarder(logRotator(numToKeepStr: '20'))
  }

  environment {
    COMPOSE_PROJECT_NAME = 'zbank-credit-card-app'
    DOCKER_BUILDKIT = '1'
    DB_USERNAME = 'zbank'
    MYSQL_HOST_PORT = '13306'
    API_GATEWAY_HOST_PORT = '8081'
  }

  stages {
    stage('Backend tests') {
      steps {
        sh 'mvn -B -ntp clean verify'
      }
    }

    stage('Frontend tests and build') {
      steps {
        dir('frontend') {
          sh 'npm ci'
          sh 'mkdir -p reports'
          sh 'npm test -- --reporter=default --reporter=junit --outputFile=reports/junit.xml'
          sh 'npm run build'
        }
      }
    }

    stage('Build container images') {
      steps {
        sh 'docker compose --profile app build'
      }
    }

    stage('Deploy to Compose staging') {
      when { branch 'main' }
      steps {
        withCredentials([
          string(credentialsId: 'zbank-jwt-secret', variable: 'JWT_SECRET'),
          string(credentialsId: 'zbank-document-hash-key', variable: 'DOCUMENT_HASH_KEY'),
          string(credentialsId: 'zbank-data-encryption-key', variable: 'DATA_ENCRYPTION_KEY'),
          string(credentialsId: 'zbank-db-password', variable: 'DB_PASSWORD'),
          string(credentialsId: 'zbank-mysql-root-password', variable: 'MYSQL_ROOT_PASSWORD'),
          string(credentialsId: 'zbank-openai-api-key', variable: 'OPENAI_API_KEY')
        ]) {
          sh '''
            set -eu
            docker compose --profile app up -d --build
            for attempt in $(seq 1 90); do
              if curl --fail --silent http://localhost:8081/actuator/health >/dev/null \
                 && curl --fail --silent http://localhost:5173/ >/dev/null; then
                echo "Compose staging is healthy"
                exit 0
              fi
              sleep 2
            done
            docker compose --profile app ps
            docker compose --profile app logs --tail=100
            exit 1
          '''
        }
      }
    }
  }

  post {
    always {
      junit allowEmptyResults: true, testResults: '**/target/surefire-reports/TEST-*.xml, frontend/reports/junit.xml'
      archiveArtifacts allowEmptyArchive: true, artifacts: '**/target/*.jar, frontend/dist/**'
    }
  }
}
