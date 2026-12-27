pipeline {
    agent any
    tools {
        jdk 'JAVA_HOME'
        maven 'M2_HOME'
    }
    environment {
        REGISTRY = 'localhost:5000'
        IMAGE    = 'backend-app'
    }
    stages {
        stage('GIT') {
            steps {
                checkout scm
            }
        }
        stage('Démarrage MySQL') {
            steps {
                sh '''
                    docker network create devops-net || true
                    if [ -z "$(docker ps -aq -f name=^mysql$)" ]; then
                        docker run -d --name mysql --network devops-net -p 3306:3306 \
                          -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=test_db \
                          -v mysql-data:/var/lib/mysql --restart always mysql:8.0
                        sleep 30
                    else
                        docker start mysql
                    fi
                '''
            }
        }
        stage('Build') {
            steps {
                sh 'mvn clean compile'
            }
        }
        stage('Tests') {
            steps {
                sh 'mvn test'
            }
        }
        stage('SonarQube') {
            steps {
                withSonarQubeEnv('sonarqube') {
                    sh 'mvn org.sonarsource.scanner.maven:sonar-maven-plugin:sonar'
                }
            }
        }
        stage('Quality Gate') {
            steps {
                timeout(time: 5, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }
        stage('Package') {
            steps {
                sh 'mvn package -DskipTests'
            }
        }
        stage('Docker Build') {
            steps {
                sh 'docker build -t $IMAGE:latest .'
            }
        }
        stage('Docker Push') {
            steps {
                withCredentials([usernamePassword(credentialsId: 'docker-registry',
                                 usernameVariable: 'REG_USER', passwordVariable: 'REG_PASS')]) {
                    sh '''
                        echo "$REG_PASS" | docker login $REGISTRY -u "$REG_USER" --password-stdin
                        docker tag $IMAGE:latest $REGISTRY/$IMAGE:latest
                        docker push $REGISTRY/$IMAGE:latest
                    '''
                }
            }
        }
        stage('Déploiement backend') {
            steps {
                sh '''
                    docker rm -f backend-app || true
                    docker run -d --name backend-app --network devops-net -p 8089:8080 \
                      -e SPRING_DATASOURCE_URL="jdbc:mysql://mysql:3306/test_db?createDatabaseIfNotExist=true" \
                      -e SPRING_DATASOURCE_USERNAME=root -e SPRING_DATASOURCE_PASSWORD=root \
                      $REGISTRY/$IMAGE:latest
                '''
            }
        }
        stage('Vérification') {
            steps {
                sh 'sleep 30'
                sh 'docker ps'
                sh 'docker logs --tail 20 backend-app'
            }
        }
    }
}
