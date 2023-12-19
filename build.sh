#!/bin/bash
#usage - ./build.sh -by -iy -py -v22.08.02.1

build="n";
image="n";
push="n";

while getopts b:i:p:v: flag
do
    case "${flag}" in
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
	mvn package -DskipTests=true
	echo "Build project done"
fi

if [ $image == "y" ];
then
	echo "Build docker image"
        docker build -t tsc-rollup-api .
        docker tag tsc-rollup-api:latest 582780350629.dkr.ecr.ap-south-1.amazonaws.com/tsc-rollup-api:$version
	echo "Build docker image done"
fi

if [ $push == "y" ];
then
	echo "Push images to ECR"
        docker push 582780350629.dkr.ecr.ap-south-1.amazonaws.com/tsc-rollup-api:$version
	echo "Push images to ECR done"
fi
