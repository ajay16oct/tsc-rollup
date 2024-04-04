#!/bin/bash
#usage - ./build.sh -by -iy -py -v22.08.02.1

build="n";
image="n";
push="n";

while getopts e:b:i:p:v: flag
do
    case "${flag}" in
    	e) env=${OPTARG};;
        b) build=${OPTARG};;
        i) image=${OPTARG};;
        p) push=${OPTARG};;
	v) version=${OPTARG};;
    esac
done

echo "Building"
if [ "$build" == "y" ];
then
	echo "Build project"
	mvn clean package -DskipTests=true
	echo "Build project done"
fi

if [ $image == "y" ];
then
	echo "Build docker image"
        docker build -t rollup .
        docker tag rollup:latest 582780350629.dkr.ecr.ap-south-1.amazonaws.com/rollup:$env.$version
	echo "Build docker image done"
fi

if [ $push == "y" ];
then
	echo "Push images to ECR"
        docker push 582780350629.dkr.ecr.ap-south-1.amazonaws.com/rollup:$env.$version
	MANIFEST=$(aws ecr batch-get-image --repository-name rollup --image-ids imageTag=$env.$version --output text --query 'images[].imageManifest')
    aws ecr put-image --repository-name rollup --image-tag current.$env --image-manifest "$MANIFEST" > /dev/null
	echo "Push images to ECR done"
fi
