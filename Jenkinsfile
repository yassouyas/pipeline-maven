pipeline {
    agent any
    tools {
        jdk 'JAVA_HOME'
        maven 'M2_HOME'
    }
    parameters {
        booleanParam(name: 'SONARQUBE', defaultValue: true, description: 'Analyse SonarQube + Quality Gate')
        booleanParam(name: 'DEPLOY_DOCKER', defaultValue: true, description: 'Registry + deploiement Docker')
        booleanParam(name: 'DEPLOY_K8S', defaultValue: true, description: 'Deploiement Kubernetes (Minikube)')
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
            when { expression { params.SONARQUBE } }
            steps {
                withSonarQubeEnv('sonarqube') {
                    sh 'mvn org.sonarsource.scanner.maven:sonar-maven-plugin:sonar'
                }
            }
        }
        stage('Quality Gate') {
            when { expression { params.SONARQUBE } }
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
            when { expression { params.DEPLOY_DOCKER } }
            steps {
                sh 'docker build -t $IMAGE:latest .'
            }
        }
        stage('Docker Push') {
            when { expression { params.DEPLOY_DOCKER } }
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
        stage('Déploiement backend Docker') {
            when { expression { params.DEPLOY_DOCKER } }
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
        stage('Vérification Docker') {
            when { expression { params.DEPLOY_DOCKER } }
            steps {
                sh 'sleep 30'
                sh 'docker ps'
                sh 'docker logs --tail 20 backend-app'
            }
        }
        stage('Build images K8s') {
            when { expression { params.DEPLOY_K8S } }
            steps {
                sh 'docker build -t spring-backend:1.0 .'
                dir('frontend') {
                    sh 'docker build -t angular-frontend:1.0 .'
                }
            }
        }
        stage('Chargement images Minikube') {
            when { expression { params.DEPLOY_K8S } }
            steps {
                sh 'sudo -u vagrant -H /usr/local/bin/minikube image load spring-backend:1.0'
                sh 'sudo -u vagrant -H /usr/local/bin/minikube image load angular-frontend:1.0'
            }
        }
        stage('Déploiement Kubernetes') {
            when { expression { params.DEPLOY_K8S } }
            steps {
                sh '''
                    kubectl apply -f k8s-app/namespace.yaml
                    kubectl apply -f k8s-app/mysql/
                    kubectl rollout status deployment/mysql -n devops --timeout=900s
                    kubectl apply -f k8s-app/backend/
                    kubectl apply -f k8s-app/frontend/
                    kubectl rollout restart deployment/spring-backend deployment/frontend -n devops
                    kubectl rollout status deployment/spring-backend -n devops --timeout=900s
                    kubectl rollout status deployment/frontend -n devops --timeout=900s
                '''
            }
        }
        stage('Test Kubernetes') {
            when { expression { params.DEPLOY_K8S } }
            steps {
                sh '''
                    kubectl get deployments,replicasets,pods,services -n devops
                    kubectl get pv,pvc -n devops
                    MINIKUBE_IP=$(sudo -u vagrant -H /usr/local/bin/minikube ip)
                    echo "Test API :"
                    curl -sf http://$MINIKUBE_IP:30081/api/entreprise/all
                    echo ""
                    curl -sf -o /dev/null -w "Test frontend : HTTP %{http_code}\\n" http://$MINIKUBE_IP:30080/
                '''
            }
        }
    }
}
